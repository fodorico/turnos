"""Tanda 122: loyalty points, the referral reward, branches, API keys, webhooks, the booking
button, the customer's own page and questions with choices."""

from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business
from tests.test_tanda121_api import panel_id


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": fields.pop("who", customer()),
        **fields,
    }


async def free(client: AsyncClient) -> dict[str, Any]:
    return await set_up_business(client, deposit_kind="none", deposit_value=0)


async def complete(client: AsyncClient, booking_id: int) -> None:
    done = await client.post(f"/api/bookings/{booking_id}/status", json={"status": "completed"})
    assert done.status_code == 200, done.text


async def test_points_are_earned_used_and_given_back(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await free(client)
    await client.patch(
        "/api/business",
        json={
            "points_per_thousand": 10,
            "points_online_bonus": 5,
            "point_value_minor": 1000,
            "points_min_redeem": 50,
        },
    )
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    made = (await other_client.post(url, json=body(setup, at(day, 9)))).json()
    bid = await panel_id(client, made)
    await complete(client, bid)
    customer_id = (await client.get("/api/customers")).json()[0]["id"]
    points = (await client.get(f"/api/customers/{customer_id}/points")).json()
    # $10.000 at 10 points per $1.000, plus 5 for booking online.
    assert points["points"] == 105
    assert points["value_minor"] == 105_000 and points["can_redeem"]
    view = (await other_client.get(f"/api/public/bookings/{made['manage_token']}")).json()
    assert view["points"] == 105 and view["can_redeem_points"]
    used = await other_client.post(
        f"/api/public/bookings/{made['manage_token']}/points", json={"points": 60}
    )
    assert used.status_code == 200, used.text
    assert used.json()["points"] == 45 and used.json()["credit_minor_left"] == 60_000
    too_few = await other_client.post(
        f"/api/public/bookings/{made['manage_token']}/points", json={}
    )
    assert too_few.json()["detail"] == "not_enough_points"
    adjusted = await client.post(
        f"/api/customers/{customer_id}/points", json={"change": 10, "note": "Regalo"}
    )
    assert adjusted.json()["points"] == 55
    # Marked attended by mistake: the visit's points go back.
    await client.post(f"/api/bookings/{bid}/status", json={"status": "no_show"})
    after = (await client.get(f"/api/customers/{customer_id}/points")).json()
    assert after["points"] == 0
    report = (await client.get("/api/reports/points")).json()
    assert report["earned"] == 105 and report["redeemed"] == 60


async def test_referral_reward_and_minimum(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free(client)
    await client.patch(
        "/api/business",
        json={"referral_percent": 10, "referral_reward_minor": 200_000, "referral_min_minor": 0},
    )
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    first = (await other_client.post(url, json=body(setup, at(day, 9)))).json()
    friend = {"full_name": "Luz Pérez", "phone": "+54 9 11 4444-1111"}
    made = await other_client.post(
        url, json=body(setup, at(day, 10), who=friend, referral_code=first["referral_code"])
    )
    assert made.json()["price_minor"] == 900_000
    await complete(client, await panel_id(client, made.json()))
    people = {c["full_name"]: c for c in (await client.get("/api/customers")).json()}
    assert people["Ana Gómez"]["credit_minor"] == 200_000
    top = (await client.get("/api/reports/referrers")).json()
    assert top[0]["name"] == "Ana Gómez" and top[0]["first_visits"] == 1
    # Under the minimum, the friend pays the full price.
    await client.patch("/api/business", json={"referral_min_minor": 2_000_000})
    other = {"full_name": "Sol Díaz", "phone": "+54 9 11 4444-2222"}
    full = await other_client.post(
        url, json=body(setup, at(day, 11), who=other, referral_code=first["referral_code"])
    )
    assert full.json()["price_minor"] == 1_000_000


async def test_locations_and_their_messages(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free(client)
    made = await client.post(
        "/api/locations",
        json={"name": "Palermo", "address": "Honduras 4000", "note": "Timbre 2"},
    )
    assert made.status_code == 201, made.text
    loc = made.json()["id"]
    moved = await client.put(
        f"/api/resources/{setup['resource_id']}/location", json={"location_id": loc}
    )
    assert moved.json()["location_id"] == loc
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["locations"][0]["name"] == "Palermo"
    assert page["services"][0]["resources"][0]["location_id"] == loc
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    booked = (await other_client.post(url, json=body(setup, at(day, 9)))).json()
    view = (await other_client.get(f"/api/public/bookings/{booked['manage_token']}")).json()
    assert view["location_name"] == "Palermo" and view["location_address"] == "Honduras 4000"
    outbox = (await client.get("/api/notifications")).json()
    assert any("Sede: Palermo" in n["body"] for n in outbox)
    listed = (await client.get("/api/locations")).json()
    assert listed[0]["resources"] == 1
    await complete(client, await panel_id(client, booked))
    report = (
        await client.get(
            "/api/reports/locations",
            params={"from": at(day, 0), "to": at(day, 23)},
        )
    ).json()
    assert report[0]["location"] == "Palermo" and report[0]["bookings"] == 1


async def test_api_keys_and_webhooks(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free(client)
    key = (await client.post("/api/api-keys", json={"name": "Mi web"})).json()
    assert key["key"].startswith("tk_")
    listed = (await client.get("/api/api-keys")).json()
    assert listed[0]["prefix"] == key["key"][:10] and listed[0]["key"] == ""
    hook = await client.post(
        "/api/webhooks",
        json={"url": "https://ejemplo.com/hook", "events": ["booking.created", "deposit.paid"]},
    )
    assert hook.status_code == 201, hook.text
    hook_id = hook.json()["id"]
    bad = await client.post(
        "/api/webhooks", json={"url": "http://x", "events": ["booking.created"]}
    )
    assert bad.status_code == 422
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    await other_client.post(url, json=body(setup, at(day, 9)))
    deliveries = (await client.get(f"/api/webhooks/{hook_id}/deliveries")).json()
    assert deliveries[0]["event"] == "booking.created"
    assert deliveries[0]["signature"].startswith("sha256=")
    test = (await client.post(f"/api/webhooks/{hook_id}/test")).json()
    assert test["event"] == "test"
    headers = {"Authorization": f"Bearer {key['key']}"}
    rows = await other_client.get(
        "/api/v1/bookings", params={"from": at(day, 0), "to": at(day, 23)}, headers=headers
    )
    assert rows.status_code == 200, rows.text
    assert rows.json()[0]["customer_name"] == "Ana Gómez"
    assert (await other_client.get("/api/v1/services", headers=headers)).json()[0]["name"]
    assert (await other_client.get("/api/v1/customers", headers=headers)).json()
    await client.post(f"/api/api-keys/{key['id']}/revoke")
    gone = await other_client.get("/api/v1/services", headers=headers)
    assert gone.status_code == 401 and gone.json()["detail"] == "invalid_key"
    embed = (await client.get("/api/embed")).json()
    assert "iframe" in embed["iframe"] and setup["slug"] in embed["button"]


async def test_customer_portal(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free(client)
    base = f"/api/public/businesses/{setup['slug']}/portal"
    off = await other_client.post(f"{base}/code", json={"phone": "+54 9 11 5555-0000"})
    assert off.status_code == 404
    await client.patch("/api/business", json={"customer_portal": True})
    day = a_week_ahead()
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings", json=body(setup, at(day, 9))
    )
    unknown = (await other_client.post(f"{base}/code", json={"phone": "1100001111"})).json()
    assert unknown == {"sent": True, "demo_code": ""}
    sent = (await other_client.post(f"{base}/code", json={"phone": "+54 9 11 5555-0000"})).json()
    code = sent["demo_code"]
    assert len(code) == 6
    wrong = await other_client.post(
        f"{base}/enter", json={"phone": "+54 9 11 5555-0000", "code": "000000"}
    )
    assert wrong.status_code == 401
    entered = await other_client.post(
        f"{base}/enter", json={"phone": "+54 9 11 5555-0000", "code": code}
    )
    token = entered.json()["token"]
    headers = {"Authorization": f"Bearer {token}"}
    page = (await other_client.get(base, headers=headers)).json()
    assert page["full_name"] == "Ana Gómez" and len(page["upcoming"]) == 1
    changed = await other_client.patch(
        base, json={"email": "ana@example.com", "contact_preference": "email"}, headers=headers
    )
    assert changed.json()["email"] == "ana@example.com"
    await other_client.post(f"{base}/out", headers=headers)
    assert (await other_client.get(base, headers=headers)).status_code == 401


async def test_questions_with_choices(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free(client)
    sid = setup["service"]["id"]
    questions = [
        {"label": "¿Color?", "kind": "choice", "options": ["Rubio", "Castaño"], "required": True},
        {"label": "¿Primera vez?", "kind": "yes_no"},
        {"label": "Edad", "kind": "number"},
    ]
    saved = await client.patch(f"/api/services/{sid}", json={"questions": questions})
    assert saved.status_code == 200, saved.text
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    bad = await other_client.post(url, json=body(setup, at(day, 9), answers=["Verde", "", ""]))
    assert bad.json()["detail"] == "invalid_answer"
    bad = await other_client.post(url, json=body(setup, at(day, 9), answers=["Rubio", "", "x"]))
    assert bad.json()["detail"] == "invalid_answer"
    ok = await other_client.post(url, json=body(setup, at(day, 9), answers=["Rubio", "Sí", "30"]))
    assert ok.status_code == 201, ok.text
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["questions"][0]["options"] == ["Rubio", "Castaño"]
    report = (await client.get("/api/reports/answers")).json()
    assert {"question": "¿Color?", "answer": "Rubio", "count": 1}.items() <= report[0].items()
