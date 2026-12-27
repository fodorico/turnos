from datetime import timedelta
from typing import Any

from httpx import AsyncClient
from sqlalchemy import update
from sqlalchemy.ext.asyncio import AsyncEngine

from app.models import Booking
from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": fields.pop("who", customer()),
        **fields,
    }


async def test_birthday_discount_once_in_their_month(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"birthday_percent": 10, "ask_birthday": True})
    day = a_week_ahead()
    who = customer(birth_month=day.month, birth_day=1)
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    first = await other_client.post(url, json=body(setup, at(day, 9), who=who))
    assert first.status_code == 201, first.text
    assert first.json()["price_minor"] == 900_000
    second = await other_client.post(url, json=body(setup, at(day, 11), who=who))
    assert second.json()["price_minor"] == 1_000_000


async def test_reviews_toggle_success_message_and_specialties(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        f"/api/resources/{setup['resource_id']}", json={"specialties": ["Color", "Corte"]}
    )
    await client.patch(
        "/api/business", json={"show_reviews": False, "success_message": "¡Gracias por elegirnos!"}
    )
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["success_message"] == "¡Gracias por elegirnos!"
    assert page["reviews"] == [] and page["rating_count"] == 0
    assert page["services"][0]["resources"][0]["specialties"] == ["Color", "Corte"]
    reviews = (await other_client.get(f"/api/public/businesses/{setup['slug']}/reviews")).json()
    assert reviews["reviews"] == []


async def test_customer_details_next_booking_and_cancel_counts(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    made = await book(other_client, setup, at(day, 9))
    later = await book(other_client, setup, at(day, 11))
    ana = (await client.get("/api/customers")).json()[0]
    assert ana["next_booking_at"].startswith(f"{day}T12:00")
    saved = await client.patch(
        f"/api/customers/{ana['id']}",
        json={"contact_preference": "whatsapp", "blocked": True, "blocked_reason": "Debe dos"},
    )
    assert saved.json()["contact_preference"] == "whatsapp"
    assert saved.json()["blocked_reason"] == "Debe dos"
    await other_client.post(f"/api/public/bookings/{made['manage_token']}/cancel", json={})
    found = (await client.get("/api/bookings/search", params={"q": later["code"]})).json()
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "cancelled"})
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["cancelled_by_customer"] == 1 and report["cancelled_by_business"] == 1


async def test_requests_expire_after_the_business_hours(
    client: AsyncClient, other_client: AsyncClient, engine: AsyncEngine
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        "/api/business", json={"requires_approval": True, "approval_expiry_hours": 2}
    )
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    assert made["status"] == "pending_approval"
    async with engine.begin() as connection:
        await connection.execute(
            update(Booking).values(created_at=Booking.created_at - timedelta(hours=3))
        )
    await client.get("/api/bookings/review")
    mine = (await other_client.get(f"/api/public/bookings/{made['manage_token']}")).json()
    assert mine["status"] == "expired"
