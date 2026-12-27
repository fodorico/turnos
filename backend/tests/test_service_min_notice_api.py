from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_a_service_can_ask_for_more_notice_than_the_business(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    assert service["min_notice_minutes"] is None
    url = f"/api/public/businesses/{setup['slug']}"
    day = a_week_ahead()
    params = {"service_id": service["id"], "day": day.isoformat()}
    assert (await other_client.get(f"{url}/availability", params=params)).json()["slots"]
    ten_days = 10 * 24 * 60
    saved = await client.patch(
        f"/api/services/{service['id']}", json={"min_notice_minutes": ten_days}
    )
    assert saved.json()["min_notice_minutes"] == ten_days
    assert (await other_client.get(f"{url}/availability", params=params)).json()["slots"] == []
    refused = await other_client.post(
        f"{url}/bookings",
        json={"service_id": service["id"], "starts_at": at(day, 9), "customer": customer()},
    )
    assert refused.status_code == 422
    # Other changes leave it as it is; null goes back to the business's notice.
    renamed = await client.patch(f"/api/services/{service['id']}", json={"name": "Corte largo"})
    assert renamed.json()["min_notice_minutes"] == ten_days
    back = await client.patch(f"/api/services/{service['id']}", json={"min_notice_minutes": None})
    assert back.json()["min_notice_minutes"] is None
    assert (await other_client.get(f"{url}/availability", params=params)).json()["slots"]
    too_far = await client.patch(
        f"/api/services/{service['id']}", json={"min_notice_minutes": 31 * 24 * 60}
    )
    assert too_far.status_code == 422
