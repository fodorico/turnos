import asyncio
from datetime import UTC, datetime, timedelta
from typing import Any

from httpx import AsyncClient
from sqlalchemy import update
from sqlalchemy.ext.asyncio import AsyncEngine

from app.models import Booking
from tests.helpers import a_week_ahead, at, customer, set_up_business


async def _yoga(client: AsyncClient, setup: dict[str, Any], capacity: int = 4) -> dict[str, Any]:
    """A 60-minute yoga class for `capacity` people at $5.000 each, with a $1.000 deposit."""
    response = await client.post(
        "/api/services",
        json={
            "name": "Yoga",
            "duration_minutes": 60,
            "price_minor": 500_000,
            "deposit_kind": "fixed",
            "deposit_value": 100_000,
            "resource_ids": [setup["resource_id"]],
            "capacity": capacity,
        },
    )
    assert response.status_code == 201, response.text
    assert response.json()["capacity"] == capacity
    return dict(response.json())


async def _slots(client: AsyncClient, setup: dict[str, Any], service_id: int, **params: Any) -> Any:
    response = await client.get(
        f"/api/public/businesses/{setup['slug']}/availability",
        params={"service_id": service_id, "day": str(a_week_ahead()), **params},
    )
    assert response.status_code == 200, response.text
    return {slot["starts_at"][11:16]: slot for slot in response.json()["slots"]}


async def _book(
    client: AsyncClient, setup: dict[str, Any], service_id: int, hour: int, phone: str, **extra: Any
) -> Any:
    return await client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": service_id,
            "starts_at": at(a_week_ahead(), hour),
            "customer": customer(phone=phone),
            **extra,
        },
    )


async def test_a_class_takes_people_until_it_is_full(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    yoga = await _yoga(client, setup, capacity=4)
    assert (await _slots(other_client, setup, yoga["id"]))["13:00"]["seats_left"] == 4
    three = await _book(other_client, setup, yoga["id"], 10, "1155550001", seats=3)
    assert three.status_code == 201, three.text
    # $5.000 per person, and the fixed deposit too.
    assert three.json()["price_minor"] == 1_500_000
    assert three.json()["deposit_minor"] == 300_000
    assert three.json()["seats"] == 3
    slots = await _slots(other_client, setup, yoga["id"])
    assert slots["13:00"]["seats_left"] == 1
    # Another time of the same class can't overlap the one booked.
    assert "13:30" not in slots
    assert "13:00" not in await _slots(other_client, setup, yoga["id"], seats=2)
    too_many = await _book(other_client, setup, yoga["id"], 10, "1155550002", seats=2)
    assert too_many.status_code == 422
    assert too_many.json()["detail"] == "slot_unavailable"
    last = await _book(other_client, setup, yoga["id"], 10, "1155550003")
    assert last.status_code == 201, last.text
    assert "13:00" not in await _slots(other_client, setup, yoga["id"])
    # Nothing else fits on the resource while the class is on.
    corte = await _slots(other_client, setup, setup["service"]["id"])
    assert "13:00" not in corte
    # A cancellation frees a seat.
    await other_client.post(f"/api/public/bookings/{last.json()['manage_token']}/cancel")
    assert (await _slots(other_client, setup, yoga["id"]))["13:00"]["seats_left"] == 1


async def test_a_one_person_service_takes_one_seat(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    response = await _book(other_client, setup, setup["service"]["id"], 10, "1155550001", seats=2)
    assert response.status_code == 422
    assert response.json()["detail"] == "one_seat"


async def test_two_people_taking_the_last_seat_at_once_get_one_each(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    yoga = await _yoga(client, setup, capacity=2)
    first = await _book(other_client, setup, yoga["id"], 11, "1155550001")
    assert first.status_code == 201
    results = await asyncio.gather(
        _book(other_client, setup, yoga["id"], 11, "1155550002"),
        _book(other_client, setup, yoga["id"], 11, "1155550003"),
    )
    codes = sorted(response.status_code for response in results)
    assert codes[0] == 201
    assert codes[1] in (409, 422)


async def test_the_panel_books_and_moves_class_seats(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    yoga = await _yoga(client, setup, capacity=3)
    day = a_week_ahead()

    def panel(hour: int, phone: str, seats: int = 1) -> Any:
        return client.post(
            "/api/bookings",
            json={
                "service_id": yoga["id"],
                "resource_id": setup["resource_id"],
                "starts_at": at(day, hour),
                "customer": customer(phone=phone),
                "seats": seats,
            },
        )

    two = await panel(9, "1155550001", seats=2)
    assert two.status_code == 201, two.text
    assert two.json()["seats"] == 2
    assert (await panel(9, "1155550002")).status_code == 201
    full = await panel(9, "1155550003")
    assert full.status_code == 409
    assert full.json()["detail"] == "class_full"
    moved = await client.post(
        f"/api/bookings/{two.json()['id']}/move", json={"starts_at": at(day, 11)}
    )
    assert moved.status_code == 200, moved.text
    assert (await panel(9, "1155550003")).status_code == 201


async def test_a_weekly_class_spot_skips_full_weeks(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    yoga = await _yoga(client, setup, capacity=2)
    day = a_week_ahead()
    base = {
        "service_id": yoga["id"],
        "resource_id": setup["resource_id"],
        "starts_at": at(day, 9),
    }
    # Two people already have the second week.
    for phone in ("1155550001", "1155550002"):
        response = await client.post(
            "/api/bookings",
            json={
                **base,
                "starts_at": at(day + timedelta(weeks=1), 9),
                "customer": customer(phone=phone),
            },
        )
        assert response.status_code == 201, response.text
    series = await client.post(
        "/api/bookings/recurring",
        json={**base, "customer": customer(phone="1155550009"), "count": 3},
    )
    assert series.status_code == 201, series.text
    assert len(series.json()["created"]) == 2
    assert len(series.json()["skipped"]) == 1


async def test_a_late_payment_doesnt_overfill_a_class(
    client: AsyncClient, other_client: AsyncClient, engine: AsyncEngine
) -> None:
    setup = await set_up_business(client)
    yoga = await _yoga(client, setup, capacity=2)
    first = await _book(other_client, setup, yoga["id"], 10, "1155550001", seats=2)
    async with engine.begin() as connection:
        await connection.execute(
            update(Booking).values(hold_expires_at=datetime.now(UTC) - timedelta(minutes=1))
        )
    second = await _book(other_client, setup, yoga["id"], 10, "1155550002", seats=2)
    assert second.status_code == 201, second.text
    reference = first.json()["checkout_url"].split("/pagar/")[1].split("?")[0]
    await other_client.post(f"/api/payments/mock/{reference}", json={"approved": True})
    mine = (await other_client.get(f"/api/public/bookings/{first.json()['manage_token']}")).json()
    assert mine["status"] == "expired"
    assert mine["refund_due"] is True
