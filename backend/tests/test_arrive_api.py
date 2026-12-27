"""The customer says, with their link, that they're already at the business."""

from datetime import UTC, datetime, timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def _booked_near_now(client: AsyncClient, other_client: AsyncClient) -> str:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    created = await book(other_client, setup, at(day, 9))
    listed = await client.get(
        "/api/bookings",
        params={"from": at(day, 0), "to": at(day + timedelta(days=1), 0)},
    )
    [booking] = listed.json()
    soon = (datetime.now(UTC) + timedelta(minutes=10)).replace(microsecond=0).isoformat()
    moved = await client.post(f"/api/bookings/{booking['id']}/move", json={"starts_at": soon})
    assert moved.status_code == 200, moved.text
    return str(created["manage_token"])


async def test_the_customer_says_they_are_there(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    token = await _booked_near_now(client, other_client)
    response = await other_client.post(f"/api/public/bookings/{token}/arrive")
    assert response.status_code == 200, response.text
    assert response.json()["arrived_at"] is not None
    # Saying they're there also says they're coming.
    assert response.json()["attendance_confirmed_at"] is not None
    agenda = (
        await client.get(
            "/api/bookings",
            params={
                "from": (datetime.now(UTC) - timedelta(hours=1)).isoformat(),
                "to": (datetime.now(UTC) + timedelta(hours=2)).isoformat(),
            },
        )
    ).json()
    assert agenda[0]["arrived_at"] is not None


async def test_too_early_to_say_they_are_there(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    created = await book(other_client, setup, at(a_week_ahead(), 9))
    response = await other_client.post(f"/api/public/bookings/{created['manage_token']}/arrive")
    assert response.status_code == 409
    assert response.json()["detail"] == "not_now"
