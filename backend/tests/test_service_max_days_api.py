from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_a_service_can_take_bookings_fewer_days_ahead_than_the_business(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    assert service["max_days_ahead"] is None
    url = f"/api/public/businesses/{setup['slug']}"
    day = a_week_ahead()
    params = {"service_id": service["id"], "day": day.isoformat()}
    assert (await other_client.get(f"{url}/availability", params=params)).json()["slots"]
    saved = await client.patch(f"/api/services/{service['id']}", json={"max_days_ahead": 3})
    assert saved.json()["max_days_ahead"] == 3
    page = (await other_client.get(url)).json()
    assert page["services"][0]["max_days_ahead"] == 3
    assert (await other_client.get(f"{url}/availability", params=params)).json()["slots"] == []
    refused = await other_client.post(
        f"{url}/bookings",
        json={"service_id": service["id"], "starts_at": at(day, 9), "customer": customer()},
    )
    assert refused.status_code == 422
    # Other changes leave it as it is; null goes back to the business's days.
    renamed = await client.patch(f"/api/services/{service['id']}", json={"name": "Corte largo"})
    assert renamed.json()["max_days_ahead"] == 3
    back = await client.patch(f"/api/services/{service['id']}", json={"max_days_ahead": None})
    assert back.json()["max_days_ahead"] is None
    assert (await other_client.get(f"{url}/availability", params=params)).json()["slots"]


async def test_a_service_can_take_bookings_further_ahead_than_the_business(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    await client.patch("/api/business", json={"max_days_ahead": 5})
    url = f"/api/public/businesses/{setup['slug']}"
    day = a_week_ahead() + timedelta(days=7)
    params = {"service_id": service["id"], "day": day.isoformat()}
    assert (await other_client.get(f"{url}/availability", params=params)).json()["slots"] == []
    await client.patch(f"/api/services/{service['id']}", json={"max_days_ahead": 30})
    assert (await other_client.get(f"{url}/availability", params=params)).json()["slots"]
    too_far = await client.patch(f"/api/services/{service['id']}", json={"max_days_ahead": 400})
    assert too_far.status_code == 422
