from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": fields.pop("who", customer()),
        **fields,
    }


async def test_referrals_give_the_friend_a_discount_once(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"referral_percent": 20})
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    code = first["referral_code"]
    assert len(code) == 6 and first["referral_percent"] == 20
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    friend = {"full_name": "Luz Pérez", "phone": "+54 9 11 4444-1111"}
    made = await other_client.post(
        url, json=body(setup, at(day, 10), who=friend, referral_code=code)
    )
    assert made.status_code == 201, made.text
    assert made.json()["price_minor"] == 800_000
    again = await other_client.post(
        url, json=body(setup, at(day, 11), who=friend, referral_code=code)
    )
    assert again.json()["price_minor"] == 1_000_000
    own = await other_client.post(url, json=body(setup, at(day, 12), referral_code=code))
    assert own.json()["price_minor"] == 1_000_000
    people = {c["full_name"]: c for c in (await client.get("/api/customers")).json()}
    assert people["Ana Gómez"]["referrals"] == 1
    assert people["Luz Pérez"]["referred_by_name"] == "Ana Gómez"
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["referrals"] == 1


async def test_members_only_usual_professional_and_class_minimum(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    other = (await client.post("/api/resources", json={"name": "Julián"})).json()
    hours = [{"weekday": d, "starts": "09:00", "ends": "13:00"} for d in range(7)]
    await client.put(f"/api/resources/{other['id']}/hours", json={"hours": hours})
    service_id = setup["service"]["id"]
    await client.patch(
        f"/api/services/{service_id}", json={"resource_ids": [setup["resource_id"], other["id"]]}
    )
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    await book(other_client, setup, at(day, 12))
    await client.patch(f"/api/services/{service_id}", json={"only_tag": "socio"})
    stranger = {"full_name": "Luz Pérez", "phone": "+54 9 11 4444-1111"}
    blocked = await other_client.post(url, json=body(setup, at(day, 9), who=stranger))
    assert blocked.status_code == 403 and blocked.json()["detail"] == "members_only"
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["only_tag"] == "socio"
    ana = (await client.get("/api/customers")).json()[0]
    await client.patch(
        f"/api/customers/{ana['id']}",
        json={"tags": ["socio"], "preferred_resource_id": other["id"]},
    )
    made = await other_client.post(url, json=body(setup, at(day, 9)))
    assert made.status_code == 201, made.text
    assert made.json()["resource_id"] == other["id"]
    cleared = await client.patch(f"/api/customers/{ana['id']}", json={"preferred_resource_id": 0})
    assert cleared.json()["preferred_resource_id"] is None
    await client.patch(f"/api/services/{service_id}", json={"min_seats": 4})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["min_seats"] == 4


async def test_duration_complete_past_and_tax(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"tax_percent": 21})
    day = a_week_ahead()
    made = await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 11))
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    booking_id = found[0]["id"]
    longer = await client.put(f"/api/bookings/{booking_id}/duration", json={"minutes": 90})
    assert longer.status_code == 200, longer.text
    # 9 local in Buenos Aires (UTC-3) plus 90 minutes.
    assert longer.json()["ends_at"].startswith(f"{day}T13:30")
    too_long = await client.put(f"/api/bookings/{booking_id}/duration", json={"minutes": 150})
    assert too_long.status_code == 409 and too_long.json()["detail"] == "slot_taken"
    receipt = (
        await other_client.get(f"/api/public/bookings/{made['manage_token']}/receipt")
    ).json()
    assert receipt["tax_percent"] == 21
    assert receipt["tax_minor"] == round(1_000_000 * 21 / 121)
    nothing = await client.post("/api/bookings/complete-past")
    assert nothing.json()["completed"] == 0
