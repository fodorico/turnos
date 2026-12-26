from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def _miss(
    client: AsyncClient, other_client: AsyncClient, setup: dict[str, Any], hour: int
) -> None:
    """Book at that hour a week ahead and mark it as a no-show."""
    day = a_week_ahead()
    created = await book(other_client, setup, at(day, hour))
    listed = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    target = next(b for b in listed if b["starts_at"] == created["starts_at"])
    await client.post(f"/api/bookings/{target['id']}/status", json={"status": "no_show"})


async def test_after_too_many_no_shows_a_deposit_is_due(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    business = (
        await client.patch("/api/business", json={"no_show_limit": 2, "no_show_rule": "deposit"})
    ).json()
    assert business["no_show_limit"] == 2
    assert business["no_show_rule"] == "deposit"
    await _miss(client, other_client, setup, 9)
    # One no-show is below the limit: still no deposit.
    await _miss(client, other_client, setup, 10)
    # Even a trusted customer pays half the price once the limit is reached.
    customers = (await client.get("/api/customers")).json()
    await client.patch(f"/api/customers/{customers[0]['id']}", json={"trusted": True})
    third = await book(other_client, setup, at(a_week_ahead(), 11))
    assert third["status"] == "pending_deposit"
    assert third["deposit_minor"] == setup["service"]["price_minor"] // 2
    assert third["checkout_url"]
    # Another customer is not affected.
    other = (
        await other_client.post(
            f"/api/public/businesses/{setup['slug']}/bookings",
            json={
                "service_id": setup["service"]["id"],
                "starts_at": at(a_week_ahead(), 12),
                "customer": customer(full_name="Bruno Díaz", phone="1155550002"),
            },
        )
    ).json()
    assert other["status"] == "confirmed"


async def test_after_too_many_no_shows_online_booking_stops(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"no_show_limit": 1, "no_show_rule": "block"})
    await _miss(client, other_client, setup, 9)
    response = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead(), 11),
            "customer": customer(),
        },
    )
    assert response.status_code == 403
    assert response.json()["detail"] == "too_many_no_shows"
    # Turning the rule off lets them book again.
    await client.patch("/api/business", json={"no_show_limit": 0})
    assert (await book(other_client, setup, at(a_week_ahead(), 11)))["status"] == "confirmed"
