from datetime import date, datetime, timedelta

from httpx import AsyncClient

from tests.helpers import TZ, at, customer, set_up_business


async def test_a_service_can_have_its_own_limit_to_cancel(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    assert service["cancel_until_hours"] is None
    url = f"/api/public/businesses/{setup['slug']}"
    day: date = datetime.now(TZ).date() + timedelta(days=3)
    made = await other_client.post(
        f"{url}/bookings",
        json={"service_id": service["id"], "starts_at": at(day, 10), "customer": customer()},
    )
    assert made.status_code == 201, made.text
    token = made.json()["manage_token"]
    mine = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert mine["can_change"] is True
    # Four days before the start: the booking, three days ahead, can't be cancelled any more.
    saved = await client.patch(
        f"/api/services/{service['id']}", json={"cancel_until_hours": 4 * 24}
    )
    assert saved.json()["cancel_until_hours"] == 96
    page = (await other_client.get(url)).json()
    assert page["services"][0]["cancel_until_hours"] == 96
    mine = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert mine["can_change"] is False
    refused = await other_client.post(f"/api/public/bookings/{token}/cancel")
    assert refused.status_code == 409
    assert refused.json()["detail"] == "too_late"
    # Null goes back to the business's limit.
    await client.patch(f"/api/services/{service['id']}", json={"cancel_until_hours": None})
    cancelled = await other_client.post(f"/api/public/bookings/{token}/cancel")
    assert cancelled.status_code == 200
    assert cancelled.json()["status"] == "cancelled"
