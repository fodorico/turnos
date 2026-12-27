from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_a_panel_only_service_stays_off_the_booking_page(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    assert service["online"] is True
    off = await client.patch(f"/api/services/{service['id']}", json={"online": False})
    assert off.status_code == 200, off.text
    assert off.json()["online"] is False
    url = f"/api/public/businesses/{setup['slug']}"
    assert (await other_client.get(url)).json()["services"] == []
    day = a_week_ahead()
    refused = await other_client.post(
        f"{url}/bookings",
        json={"service_id": service["id"], "starts_at": at(day, 9), "customer": customer()},
    )
    assert refused.status_code == 404
    assert refused.json()["detail"] == "service_not_found"
    quote = await other_client.post(f"{url}/quote", json={"service_id": service["id"]})
    assert quote.status_code == 404
    # The team still books it, and its customer can move it with their link.
    booked = await client.post(
        "/api/bookings",
        json={
            "service_id": service["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(day, 9),
            "customer": customer(),
        },
    )
    assert booked.status_code == 201, booked.text
    slots = await other_client.get(
        f"{url}/availability", params={"service_id": service["id"], "day": day.isoformat()}
    )
    assert slots.status_code == 200
    assert slots.json()["slots"]
    on = await client.patch(f"/api/services/{service['id']}", json={"online": True})
    assert on.json()["online"] is True
    assert [s["id"] for s in (await other_client.get(url)).json()["services"]] == [service["id"]]
    assert (await client.post(f"/api/services/{service['id']}/duplicate")).json()["online"] is True
