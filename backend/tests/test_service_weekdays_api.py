from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_a_service_is_offered_on_its_weekdays_only(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    day = a_week_ahead()
    other_day = day + timedelta(days=1)
    changed = await client.patch(
        f"/api/services/{service['id']}", json={"weekdays": [day.weekday(), day.weekday()]}
    )
    assert changed.status_code == 200, changed.text
    assert changed.json()["weekdays"] == [day.weekday()]
    url = f"/api/public/businesses/{setup['slug']}"
    assert (await other_client.get(url)).json()["services"][0]["weekdays"] == [day.weekday()]

    on = await other_client.get(
        f"{url}/availability", params={"service_id": service["id"], "day": str(day)}
    )
    assert on.json()["slots"]
    off = await other_client.get(
        f"{url}/availability", params={"service_id": service["id"], "day": str(other_day)}
    )
    assert off.json()["slots"] == []
    refused = await other_client.post(
        f"{url}/bookings",
        json={"service_id": service["id"], "starts_at": at(other_day, 9), "customer": customer()},
    )
    assert refused.status_code == 409
    assert refused.json()["detail"] == "day_not_offered"
    mine = await book(other_client, setup, at(day, 9))
    moved = await other_client.post(
        f"/api/public/bookings/{mine['manage_token']}/move", json={"starts_at": at(other_day, 9)}
    )
    assert moved.status_code == 409
    # The panel still books it any day; an empty list offers it every day.
    panel = await client.post(
        "/api/bookings",
        json={
            "service_id": service["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(other_day, 10),
            "customer": customer(),
        },
    )
    assert panel.status_code == 201, panel.text
    await client.patch(f"/api/services/{service['id']}", json={"weekdays": []})
    again = await other_client.get(
        f"{url}/availability", params={"service_id": service["id"], "day": str(other_day)}
    )
    assert again.json()["slots"]
    bad = await client.patch(f"/api/services/{service['id']}", json={"weekdays": [7]})
    assert bad.status_code == 422
