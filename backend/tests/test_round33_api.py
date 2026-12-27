from datetime import UTC, datetime, timedelta
from typing import Any

from httpx import AsyncClient

from app.models import Business
from app.notify import outside_quiet_hours
from tests.helpers import TZ, a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": customer(),
        **fields,
    }


def test_quiet_hours_move_messages_to_the_morning() -> None:
    business = Business(timezone="America/Argentina/Buenos_Aires", quiet_from=22, quiet_until=9)
    night = datetime(2027, 3, 3, 23, 30, tzinfo=TZ)
    assert outside_quiet_hours(business, night) == datetime(2027, 3, 4, 9, tzinfo=TZ)
    day = datetime(2027, 3, 3, 15, 0, tzinfo=TZ)
    assert outside_quiet_hours(business, day) == day
    # A reminder that would land after its own booking goes the evening before instead.
    early = datetime(2027, 3, 4, 7, 0, tzinfo=TZ)
    booking_at = datetime(2027, 3, 4, 9, 0, tzinfo=TZ)
    assert outside_quiet_hours(business, early, booking_at) == datetime(
        2027, 3, 3, 21, 30, tzinfo=TZ
    )
    off = Business(timezone="America/Argentina/Buenos_Aires", quiet_from=0, quiet_until=0)
    assert outside_quiet_hours(off, night) == night


async def test_emergency_signature_public_promos_and_featured(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        "/api/business", json={"ask_emergency": True, "message_signature": "Estudio Sol"}
    )
    await client.post(
        "/api/coupons", json={"code": "PROMO", "kind": "percent", "value": 15, "public": True}
    )
    await client.post("/api/coupons", json={"code": "SECRETO", "kind": "percent", "value": 50})
    second = await client.post(
        "/api/services",
        json={
            "name": "Color",
            "duration_minutes": 60,
            "price_minor": 100,
            "deposit_kind": "none",
            "deposit_value": 0,
            "resource_ids": [setup["resource_id"]],
            "featured": True,
        },
    )
    assert second.status_code == 201, second.text
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert [p["code"] for p in page["promos"]] == ["PROMO"]
    assert page["services"][0]["name"] == "Color" and page["services"][0]["featured"] is True
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    made = await other_client.post(
        url, json=body(setup, at(a_week_ahead(), 9), emergency_contact="Mamá 11 4444 0000")
    )
    assert made.status_code == 201, made.text
    customers = (await client.get("/api/customers")).json()
    assert customers[0]["emergency_contact"] == "Mamá 11 4444 0000"
    outbox = (await client.get("/api/notifications")).json()
    assert outbox and all(n["body"].endswith("Estudio Sol") for n in outbox)


async def test_online_places_price_change_and_cancel_upcoming(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        f"/api/services/{setup['service']['id']}", json={"capacity": 5, "online_capacity": 2}
    )
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    three = await other_client.post(url, json=body(setup, at(day, 9), seats=3))
    assert three.status_code == 422
    two = await other_client.post(url, json=body(setup, at(day, 9), seats=2))
    assert two.status_code == 201, two.text
    later = await book(other_client, setup, at(day, 11))
    found = (await client.get("/api/bookings/search", params={"q": two.json()["code"]})).json()
    changed = await client.put(
        f"/api/bookings/{found[0]['id']}/price", json={"price_minor": 1_500_000, "reason": "Amiga"}
    )
    assert changed.json()["price_minor"] == 1_500_000
    assert changed.json()["discount_minor"] == 500_000
    assert "Amiga" in changed.json()["staff_note"]
    span = {"from": str(day), "to": str(day)}
    report = (await client.get("/api/reports", params=span)).json()
    assert report["discounts_minor"] == 500_000
    customers = (await client.get("/api/customers")).json()
    done = await client.post(
        f"/api/customers/{customers[0]['id']}/cancel-upcoming", json={"reason": "Se mudó"}
    )
    assert done.json()["cancelled"] == 2
    mine = (await other_client.get(f"/api/public/bookings/{later['manage_token']}")).json()
    assert mine["status"] == "cancelled" and mine["cancel_reason"] == "Se mudó"
    assert datetime.now(UTC) - timedelta(days=1) < datetime.now(UTC)
