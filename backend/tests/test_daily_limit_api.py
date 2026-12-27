from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_a_service_takes_at_most_its_daily_limit_online(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    changed = await client.patch(f"/api/services/{service['id']}", json={"daily_limit": 2})
    assert changed.json()["daily_limit"] == 2
    url = f"/api/public/businesses/{setup['slug']}"
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 10))

    def slots_on(d: object) -> dict[str, str]:
        return {"service_id": str(service["id"]), "day": str(d)}

    full = await other_client.get(f"{url}/availability", params=slots_on(day))
    assert full.json()["slots"] == []
    refused = await other_client.post(
        f"{url}/bookings",
        json={"service_id": service["id"], "starts_at": at(day, 11), "customer": customer()},
    )
    assert refused.status_code == 409
    assert refused.json()["detail"] == "day_full"
    # The next day is free, and a move within the full day keeps its own place.
    assert (
        await other_client.get(f"{url}/availability", params=slots_on(day + timedelta(days=1)))
    ).json()["slots"]
    moved = await other_client.post(
        f"/api/public/bookings/{first['manage_token']}/move", json={"starts_at": at(day, 12)}
    )
    assert moved.status_code == 200, moved.text
    # The panel isn't held to it.
    panel = await client.post(
        "/api/bookings",
        json={
            "service_id": service["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(day, 11),
            "customer": customer(),
        },
    )
    assert panel.status_code == 201, panel.text
    # A cancel makes room again.
    await other_client.post(f"/api/public/bookings/{first['manage_token']}/cancel")
    await client.post(f"/api/bookings/{panel.json()['id']}/status", json={"status": "cancelled"})
    assert (await other_client.get(f"{url}/availability", params=slots_on(day))).json()["slots"]
