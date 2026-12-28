from datetime import UTC, datetime, timedelta

from httpx import AsyncClient
from sqlalchemy import update
from sqlalchemy.ext.asyncio import AsyncEngine

from app.models import Booking
from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def pay_reference(booking: dict[str, object]) -> str:
    url = str(booking["checkout_url"])
    return url.split("/pagar/")[1].split("?")[0]


async def free_times(client: AsyncClient, setup: dict[str, object], day: object) -> list[str]:
    service = setup["service"]
    assert isinstance(service, dict)
    response = await client.get(
        f"/api/public/businesses/{setup['slug']}/availability",
        params={"service_id": service["id"], "day": str(day)},
    )
    assert response.status_code == 200, response.text
    return [slot["starts_at"] for slot in response.json()["slots"]]


async def expire_hold(engine: AsyncEngine) -> None:
    async with engine.begin() as connection:
        await connection.execute(
            update(Booking).values(hold_expires_at=datetime.now(UTC) - timedelta(minutes=1))
        )


def same_time(a: str, b: str) -> bool:
    return datetime.fromisoformat(a) == datetime.fromisoformat(b)


async def test_the_page_lists_services_with_price_and_deposit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["name"] == "Peluquería Doña Rosa"
    [service] = page["services"]
    assert service["price_minor"] == 1_000_000
    assert service["deposit_minor"] == 300_000
    assert service["resources"] == [
        {
            "id": setup["resource_id"],
            "name": "Rosa",
            "kind": "Profesional",
            "location_id": None,
            "price_minor": None,
            "bio": "",
            "specialties": [],
            "photo_url": "",
            "away_until": None,
            "rating_average": None,
            "rating_count": 0,
            "instagram": "",
            "languages": [],
            "portfolio": [],
        }
    ]


async def test_free_times_follow_the_hours_and_the_length(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    times = await free_times(other_client, setup, day)
    # 9:00 to 12:00 every 15 minutes: 13 starts that leave room for an hour before 13:00.
    assert len(times) == 13
    assert same_time(times[0], at(day, 9))
    assert same_time(times[-1], at(day, 12))


async def test_a_deposit_holds_the_time_until_it_is_paid(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    booking = await book(other_client, setup, at(day, 10))
    assert booking["status"] == "pending_deposit"
    assert booking["deposit_minor"] == 300_000
    assert "/pagar/" in booking["checkout_url"]
    assert "/turno/" in booking["manage_url"]
    # The time and the ones overlapping it are gone for everyone else.
    times = await free_times(other_client, setup, day)
    assert not any(same_time(item, at(day, 9, 30)) for item in times)
    assert any(same_time(item, at(day, 11)) for item in times)
    again = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 10),
            "customer": customer(phone="1144443333"),
        },
    )
    assert again.status_code == 422
    assert again.json()["detail"] == "slot_unavailable"

    reference = pay_reference(booking)
    paid = await other_client.post(f"/api/payments/mock/{reference}", json={"approved": True})
    assert paid.json()["status"] == "approved"
    mine = (await other_client.get(f"/api/public/bookings/{booking['manage_token']}")).json()
    assert mine["status"] == "confirmed"
    assert mine["deposit_paid"] is True
    assert mine["checkout_url"] is None


async def test_without_a_deposit_it_is_confirmed_at_once(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    booking = await book(other_client, setup, at(a_week_ahead(), 9))
    assert booking["status"] == "confirmed"
    assert booking["checkout_url"] is None


async def test_an_unpaid_hold_runs_out_and_frees_the_time(
    client: AsyncClient, other_client: AsyncClient, engine: AsyncEngine
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 10))
    await expire_hold(engine)
    assert any(same_time(item, at(day, 10)) for item in await free_times(other_client, setup, day))
    second = await book(other_client, setup, at(day, 10))
    assert second["status"] == "pending_deposit"
    mine = (await other_client.get(f"/api/public/bookings/{first['manage_token']}")).json()
    assert mine["status"] == "expired"
    # The first customer pays late, after the time went to someone else: their deposit is
    # marked to give back and the second booking keeps the time.
    await other_client.post(f"/api/payments/mock/{pay_reference(first)}", json={"approved": True})
    mine = (await other_client.get(f"/api/public/bookings/{first['manage_token']}")).json()
    assert mine["status"] == "expired"
    assert mine["deposit_paid"] is True
    assert mine["refund_due"] is True


async def test_a_late_payment_still_confirms_if_the_time_is_free(
    client: AsyncClient, other_client: AsyncClient, engine: AsyncEngine
) -> None:
    setup = await set_up_business(client)
    booking = await book(other_client, setup, at(a_week_ahead(), 10))
    await expire_hold(engine)
    await other_client.post(f"/api/payments/mock/{pay_reference(booking)}", json={"approved": True})
    mine = (await other_client.get(f"/api/public/bookings/{booking['manage_token']}")).json()
    assert mine["status"] == "confirmed"
    assert mine["refund_due"] is False


async def test_a_rejected_payment_can_be_tried_again(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    booking = await book(other_client, setup, at(a_week_ahead(), 10))
    await other_client.post(
        f"/api/payments/mock/{pay_reference(booking)}", json={"approved": False}
    )
    token = booking["manage_token"]
    mine = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert mine["status"] == "pending_deposit"
    assert mine["checkout_url"] is None
    retry = (await other_client.post(f"/api/public/bookings/{token}/pay")).json()
    assert retry["checkout_url"] != booking["checkout_url"]
    await other_client.post(f"/api/payments/mock/{pay_reference(retry)}", json={"approved": True})
    assert (await other_client.get(f"/api/public/bookings/{token}")).json()["status"] == "confirmed"


async def test_a_payment_report_counts_once(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client)
    booking = await book(other_client, setup, at(a_week_ahead(), 10))
    reference = pay_reference(booking)
    await other_client.post(f"/api/payments/mock/{reference}", json={"approved": True})
    again = await other_client.post(f"/api/payments/mock/{reference}", json={"approved": False})
    assert again.json()["status"] == "approved"


async def test_cancel_in_time_marks_the_deposit_to_give_back(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    booking = await book(other_client, setup, at(a_week_ahead(), 10))
    await other_client.post(f"/api/payments/mock/{pay_reference(booking)}", json={"approved": True})
    token = booking["manage_token"]
    cancelled = (await other_client.post(f"/api/public/bookings/{token}/cancel")).json()
    assert cancelled["status"] == "cancelled"
    assert cancelled["refund_due"] is True
    # The business sees who cancelled.
    day = a_week_ahead()
    [item] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert item["cancelled_by"] == "customer"


async def test_too_late_to_cancel_with_the_link(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    await client.patch("/api/business", json={"cancel_until_hours": 24 * 30})
    booking = await book(other_client, setup, at(a_week_ahead(), 10))
    assert booking["can_change"] is False
    response = await other_client.post(f"/api/public/bookings/{booking['manage_token']}/cancel")
    assert response.status_code == 409
    assert response.json()["detail"] == "too_late"


async def test_move_to_another_free_time(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    booking = await book(other_client, setup, at(day, 10))
    token = booking["manage_token"]
    # Half an hour later overlaps its own current time, which doesn't count against it.
    moved = await other_client.post(
        f"/api/public/bookings/{token}/move", json={"starts_at": at(day, 10, 30)}
    )
    assert moved.status_code == 200, moved.text
    assert same_time(moved.json()["starts_at"], at(day, 10, 30))
    outside = await other_client.post(
        f"/api/public/bookings/{token}/move", json={"starts_at": at(day, 20)}
    )
    assert outside.status_code == 422


async def test_one_phone_one_customer(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 11),
            "customer": customer(phone="+5491155550000", full_name="Ana G."),
        },
    )
    items = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert {item["customer"]["id"] for item in items} == {items[0]["customer"]["id"]}
    assert items[0]["customer"]["full_name"] == "Ana G."


async def test_unknown_business(other_client: AsyncClient) -> None:
    response = await other_client.get("/api/public/businesses/no-existe")
    assert response.status_code == 404


async def test_the_page_shows_each_service_color(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    """The booking page draws each service with its agenda color."""
    setup = await set_up_business(client)
    service = setup["service"]
    assert isinstance(service, dict)
    await client.patch(f"/api/services/{service['id']}", json={"color": "#2E7D32"})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["color"] == "#2E7D32"


async def test_the_booking_says_the_business_time_zone(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    """My bookings shows each time on the business's clock."""
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    booking = await book(other_client, setup, at(a_week_ahead(), 9))
    seen = await other_client.get(f"/api/public/bookings/{booking['manage_token']}")
    assert seen.json()["timezone"] == "America/Argentina/Buenos_Aires"
