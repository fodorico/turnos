from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business
from tests.test_public_api import free_times, pay_reference, same_time


async def test_the_page_shows_the_business_profile(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    response = await client.patch(
        "/api/business",
        json={
            "description": "Cortes y color",
            "address": "Av. Corrientes 1234",
            "whatsapp": "+5491155550000",
            "instagram": "donarosa",
        },
    )
    assert response.status_code == 200, response.text
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["address"] == "Av. Corrientes 1234"
    assert page["whatsapp"] == "+5491155550000"
    assert page["requires_approval"] is False


async def test_extra_time_keeps_the_resource_blocked_after_each_booking(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(f"/api/services/{setup['service']['id']}", json={"buffer_minutes": 15})
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    times = await free_times(other_client, setup, day)
    # 9:00 to 10:00 plus 15 minutes: the next start is 10:15.
    assert not any(same_time(item, at(day, 10)) for item in times)
    assert any(same_time(item, at(day, 10, 15)) for item in times)


async def test_a_closure_takes_out_the_whole_day(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    response = await client.post(
        "/api/business/closures",
        json={
            "starts_at": at(day, 0),
            "ends_at": at(day + timedelta(days=1), 0),
            "reason": "Feriado",
        },
    )
    assert response.status_code == 201, response.text
    assert await free_times(other_client, setup, day) == []
    closure_id = response.json()["id"]
    assert (await client.delete(f"/api/business/closures/{closure_id}")).status_code == 204
    assert len(await free_times(other_client, setup, day)) == 13


async def test_with_approval_a_booking_waits_and_then_asks_the_deposit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    await client.patch("/api/business", json={"requires_approval": True})
    day = a_week_ahead()
    booking = await book(other_client, setup, at(day, 10))
    assert booking["status"] == "pending_approval"
    assert booking["checkout_url"] is None
    # It holds the time meanwhile.
    assert not any(
        same_time(item, at(day, 10)) for item in await free_times(other_client, setup, day)
    )

    [item] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    accepted = await client.post(f"/api/bookings/{item['id']}/status", json={"status": "confirmed"})
    assert accepted.status_code == 200, accepted.text
    assert accepted.json()["status"] == "pending_deposit"
    mine = (await other_client.get(f"/api/public/bookings/{booking['manage_token']}")).json()
    assert mine["checkout_url"] is not None
    await other_client.post(f"/api/payments/mock/{pay_reference(mine)}", json={"approved": True})
    mine = (await other_client.get(f"/api/public/bookings/{booking['manage_token']}")).json()
    assert mine["status"] == "confirmed"


async def test_a_rejected_request_frees_the_time(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"requires_approval": True})
    day = a_week_ahead()
    await book(other_client, setup, at(day, 10))
    [item] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    rejected = await client.post(f"/api/bookings/{item['id']}/status", json={"status": "cancelled"})
    assert rejected.json()["status"] == "cancelled"
    assert any(same_time(t, at(day, 10)) for t in await free_times(other_client, setup, day))


async def test_the_page_says_when_the_business_will_be_closed(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    await client.post(
        "/api/business/closures",
        json={
            "starts_at": at(day, 0),
            "ends_at": at(day + timedelta(days=2), 0),
            "reason": "Vacaciones",
        },
    )
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    [closure] = page["closures"]
    assert closure["reason"] == "Vacaciones"
