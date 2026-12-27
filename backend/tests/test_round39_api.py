from datetime import datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": customer(),
        **fields,
    }


async def test_service_reminder_hours_badge_and_map(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        "/api/business", json={"address": "Av. Corrientes 1234", "map_in_reminder": True}
    )
    service_id = setup["service"]["id"]
    saved = await client.patch(
        f"/api/services/{service_id}", json={"reminder_hours": 2, "badge": "-20%"}
    )
    assert saved.json()["badge"] == "-20%" and saved.json()["reminder_hours"] == 2
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["badge"] == "-20%"
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    outbox = (await client.get("/api/notifications")).json()
    reminder = next(n for n in outbox if n["kind"] == "reminder")
    starts = datetime.fromisoformat(made["starts_at"])
    assert datetime.fromisoformat(reminder["send_at"]) == starts - timedelta(hours=2)
    assert "google.com/maps" in reminder["body"] and "Corrientes" in reminder["body"]


async def test_coupon_tag_flags_and_returning_without_approval(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.post(
        "/api/coupons",
        json={"code": "SOCIOS", "kind": "percent", "value": 10, "only_tag": "socio"},
    )
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    first = await book(other_client, setup, at(day, 9))
    refused = await other_client.post(url, json=body(setup, at(day, 10), coupon_code="SOCIOS"))
    assert refused.status_code == 422 and refused.json()["detail"] == "coupon_tag"
    ana = (await client.get("/api/customers")).json()[0]
    await client.patch(f"/api/customers/{ana['id']}", json={"tags": ["socio"]})
    used = await other_client.post(url, json=body(setup, at(day, 10), coupon_code="SOCIOS"))
    assert used.status_code == 201 and used.json()["price_minor"] == 900_000
    found = (await client.get("/api/bookings/search", params={"q": first["code"]})).json()
    booking_id = found[0]["id"]
    flagged = await client.put(f"/api/bookings/{booking_id}/flag", json={"flagged": True})
    assert flagged.json()["flagged"] is True
    await client.post(f"/api/bookings/{booking_id}/status", json={"status": "completed"})
    await client.patch(
        "/api/business", json={"requires_approval": True, "returning_skip_approval": True}
    )
    again = await other_client.post(url, json=body(setup, at(day, 12)))
    assert again.json()["status"] == "confirmed"
    stranger = {"full_name": "Luz Pérez", "phone": "+54 9 11 4444-1111"}
    waiting = await other_client.post(url, json={**body(setup, at(day, 11)), "customer": stranger})
    assert waiting.json()["status"] == "pending_approval"
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    row = report["resources"][0]
    assert row["average_ticket_minor"] == 1_000_000 and row["customers"] == 1
