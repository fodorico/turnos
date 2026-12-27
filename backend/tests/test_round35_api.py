from datetime import timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": fields.pop("service_id", setup["service"]["id"]),
        "starts_at": starts_at,
        "customer": customer(),
        **fields,
    }


async def _booking_id(client: AsyncClient, code: str) -> int:
    found = (await client.get("/api/bookings/search", params={"q": code})).json()
    return int(found[0]["id"])


async def test_the_business_proposes_a_time_and_the_customer_answers(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    made = await book(other_client, setup, at(day, 9))
    booking_id = await _booking_id(client, made["code"])
    proposed = await client.post(
        f"/api/bookings/{booking_id}/propose", json={"starts_at": at(day, 11)}
    )
    assert proposed.status_code == 200, proposed.text
    outbox = (await client.get("/api/notifications")).json()
    assert any("te propone" in n["body"] for n in outbox)
    token = made["manage_token"]
    mine = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert mine["proposed_starts_at"] is not None
    accepted = await other_client.post(
        f"/api/public/bookings/{token}/proposal", json={"accept": True}
    )
    assert accepted.status_code == 200, accepted.text
    assert accepted.json()["starts_at"].startswith(f"{day}T14:00")
    assert accepted.json()["proposed_starts_at"] is None
    again = await other_client.post(f"/api/public/bookings/{token}/proposal", json={"accept": True})
    assert again.status_code == 409
    await client.post(f"/api/bookings/{booking_id}/propose", json={"starts_at": at(day, 12)})
    declined = await other_client.post(
        f"/api/public/bookings/{token}/proposal", json={"accept": False}
    )
    assert declined.json()["starts_at"].startswith(f"{day}T14:00")


async def test_credit_pays_the_deposit_and_comes_back_on_cancel(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    await client.patch("/api/business", json={"transfer_info": "Alias: estudio.sol"})
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    ana = (await client.get("/api/customers")).json()[0]
    credited = await client.post(
        f"/api/customers/{ana['id']}/credit", json={"amount_minor": 500_000, "reason": "Cortesía"}
    )
    assert credited.json()["credit_minor"] == 500_000
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    made = await other_client.post(url, json=body(setup, at(day, 11)))
    assert made.status_code == 201, made.text
    assert made.json()["status"] == "confirmed"
    assert made.json()["credit_minor"] == 300_000
    assert made.json()["transfer_info"] == "Alias: estudio.sol"
    ana = (await client.get(f"/api/customers/{ana['id']}")).json()
    assert ana["credit_minor"] == 200_000
    cancelled = await other_client.post(
        f"/api/public/bookings/{made.json()['manage_token']}/cancel", json={}
    )
    assert cancelled.status_code == 200, cancelled.text
    ana = (await client.get(f"/api/customers/{ana['id']}")).json()
    assert ana["credit_minor"] == 500_000
    assert first["status"] == "pending_deposit"


async def test_prerequisite_commission_and_trusted_without_approval(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    resource = setup["resource_id"]
    await client.patch(f"/api/resources/{resource}", json={"commission_percent": 10})
    treatment = (
        await client.post(
            "/api/services",
            json={
                "name": "Tratamiento",
                "duration_minutes": 60,
                "price_minor": 2_000_000,
                "deposit_kind": "none",
                "deposit_value": 0,
                "resource_ids": [resource],
                "requires_service_id": setup["service"]["id"],
                "commission_percent": 40,
                "price_note": "por sesión",
            },
        )
    ).json()
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    listed = {s["name"]: s for s in page["services"]}
    assert listed["Tratamiento"]["requires_service_name"] == "Corte"
    assert listed["Tratamiento"]["price_note"] == "por sesión"
    blocked = await other_client.post(url, json=body(setup, at(day, 9), service_id=treatment["id"]))
    assert blocked.status_code == 403 and blocked.json()["detail"] == "needs_previous"
    first = await book(other_client, setup, at(day, 9))
    first_id = await _booking_id(client, first["code"])
    await client.post(f"/api/bookings/{first_id}/status", json={"status": "completed"})
    made = await other_client.post(url, json=body(setup, at(day, 11), service_id=treatment["id"]))
    assert made.status_code == 201, made.text
    second_id = await _booking_id(client, made.json()["code"])
    await client.post(f"/api/bookings/{second_id}/status", json={"status": "completed"})
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    row = report["resources"][0]
    assert row["commission_minor"] == 100_000 + 800_000
    assert row["attended_minutes"] == 120
    await client.patch(
        "/api/business", json={"requires_approval": True, "trusted_skip_approval": True}
    )
    ana = (await client.get("/api/customers")).json()[0]
    await client.patch(f"/api/customers/{ana['id']}", json={"trusted": True})
    trusted = await other_client.post(url, json=body(setup, at(day + timedelta(days=1), 9)))
    assert trusted.json()["status"] == "confirmed"
