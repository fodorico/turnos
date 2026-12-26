from datetime import UTC, datetime, timedelta

from httpx import AsyncClient
from sqlalchemy import update
from sqlalchemy.ext.asyncio import AsyncEngine

from app.models import Booking
from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def panel_booking(client: AsyncClient, setup: dict[str, object], starts_at: str) -> int:
    service = setup["service"]
    assert isinstance(service, dict)
    created = await client.post(
        "/api/bookings",
        json={
            "service_id": service["id"],
            "resource_id": setup["resource_id"],
            "starts_at": starts_at,
            "customer": customer(),
        },
    )
    assert created.status_code == 201, created.text
    return int(created.json()["id"])


async def test_the_review_lists_what_needs_a_look(
    client: AsyncClient, other_client: AsyncClient, engine: AsyncEngine
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    assert (await client.get("/api/bookings/review")).json() == []
    await client.patch("/api/business", json={"requires_approval": True})
    await book(other_client, setup, at(day, 9))
    listed = await client.get(
        "/api/bookings",
        params={
            "from": at(day, 0),
            "to": at(day + timedelta(days=1), 0),
            "status": "pending_approval",
        },
    )
    [waiting] = [item["id"] for item in listed.json()]
    await client.patch("/api/business", json={"requires_approval": False})
    refund = await panel_booking(client, setup, at(day, 10))
    ended = await panel_booking(client, setup, at(day, 11))
    old = await panel_booking(client, setup, at(day, 12))
    closed = await panel_booking(client, setup, at(day + timedelta(days=1), 9))
    fine = await panel_booking(client, setup, at(day + timedelta(days=1), 10))
    past = datetime.now(UTC) - timedelta(hours=3)
    long_ago = datetime.now(UTC) - timedelta(days=20)
    async with engine.begin() as connection:
        await connection.execute(
            update(Booking).where(Booking.id == refund).values(refund_due=True)
        )
        done_at = past - timedelta(hours=2)
        for booking_id, start in ((ended, past), (old, long_ago), (closed, done_at)):
            await connection.execute(
                update(Booking)
                .where(Booking.id == booking_id)
                .values(
                    starts_at=start,
                    ends_at=start + timedelta(hours=1),
                    blocked_until=start + timedelta(hours=1),
                )
            )
    done = await client.post(f"/api/bookings/{closed}/status", json={"status": "completed"})
    assert done.status_code == 200, done.text
    items = (await client.get("/api/bookings/review")).json()
    assert [(item["reason"], item["booking"]["id"]) for item in items] == [
        ("approve", waiting),
        ("refund", refund),
        ("close", ended),
    ]
    assert items[0]["booking"]["customer"]["full_name"] == "Ana Gómez"
    assert fine not in [item["booking"]["id"] for item in items]
