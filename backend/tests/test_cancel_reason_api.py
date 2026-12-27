from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_a_cancel_keeps_its_reason(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    mine = await book(other_client, setup, at(day, 9))
    cancelled = await other_client.post(
        f"/api/public/bookings/{mine['manage_token']}/cancel",
        json={"reason": "  Me surgió un viaje  "},
    )
    assert cancelled.status_code == 200, cancelled.text
    assert cancelled.json()["status"] == "cancelled"
    assert cancelled.json()["cancel_reason"] == "Me surgió un viaje"
    listed = await client.get(
        "/api/bookings", params={"from": at(day, 0), "to": at(day + timedelta(days=1), 0)}
    )
    assert listed.json()[0]["cancel_reason"] == "Me surgió un viaje"
    # Without a body, as before, and without a reason.
    other = await book(other_client, setup, at(day, 10))
    plain = await other_client.post(f"/api/public/bookings/{other['manage_token']}/cancel")
    assert plain.status_code == 200, plain.text
    assert plain.json()["cancel_reason"] == ""

    service = setup["service"]
    panel = await client.post(
        "/api/bookings",
        json={
            "service_id": service["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(day, 11),
            "customer": customer(),
        },
    )
    booking_id = panel.json()["id"]
    by_business = await client.post(
        f"/api/bookings/{booking_id}/status",
        json={"status": "cancelled", "cancel_reason": "Rosa está enferma"},
    )
    assert by_business.status_code == 200, by_business.text
    assert by_business.json()["cancel_reason"] == "Rosa está enferma"
    too_long = await client.post(
        f"/api/bookings/{booking_id}/status",
        json={"status": "cancelled", "cancel_reason": "x" * 201},
    )
    assert too_long.status_code == 422
