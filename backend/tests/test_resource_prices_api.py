from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_a_professional_can_charge_their_own_price(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    service = setup["service"]
    rosa = setup["resource_id"]
    other = await client.post("/api/resources", json={"name": "Julián", "kind": "Profesional"})
    julian = other.json()["id"]
    hours = [{"weekday": day, "starts": "09:00", "ends": "13:00"} for day in range(7)]
    await client.put(f"/api/resources/{julian}/hours", json={"hours": hours})
    await client.patch(f"/api/services/{service['id']}", json={"resource_ids": [rosa, julian]})
    prices_url = f"/api/services/{service['id']}/resource-prices"
    assert (await client.get(prices_url)).json() == []
    saved = await client.put(
        prices_url, json={"prices": [{"resource_id": julian, "price_minor": 1_500_000}]}
    )
    assert saved.status_code == 200, saved.text
    assert saved.json() == [{"resource_id": julian, "price_minor": 1_500_000}]
    assert (await client.get(prices_url)).json() == saved.json()
    # Changing who does the service keeps the prices.
    await client.patch(f"/api/services/{service['id']}", json={"resource_ids": [rosa, julian]})
    assert (await client.get(prices_url)).json() == saved.json()

    url = f"/api/public/businesses/{setup['slug']}"
    page = (await client.get(url)).json()
    by_id = {r["id"]: r["price_minor"] for r in page["services"][0]["resources"]}
    assert by_id == {rosa: None, julian: 1_500_000}
    day = a_week_ahead()
    slots = (
        await client.get(
            f"{url}/availability",
            params={"service_id": service["id"], "day": day.isoformat(), "resource_id": julian},
        )
    ).json()["slots"]
    assert slots[0]["price_minor"] == 1_500_000
    quote = await client.post(
        f"{url}/quote", json={"service_id": service["id"], "resource_id": julian}
    )
    assert quote.json()["price_minor"] == 1_500_000
    plain = await client.post(f"{url}/quote", json={"service_id": service["id"]})
    assert plain.json()["price_minor"] == 1_000_000

    with_julian = await client.post(
        f"{url}/bookings",
        json={
            "service_id": service["id"],
            "resource_id": julian,
            "starts_at": at(day, 10),
            "customer": customer(),
        },
    )
    assert with_julian.status_code == 201, with_julian.text
    assert with_julian.json()["price_minor"] == 1_500_000
    assert with_julian.json()["deposit_minor"] == 450_000
    # Without picking anyone, the service's own price.
    anyone = await client.post(
        f"{url}/bookings",
        json={"service_id": service["id"], "starts_at": at(day, 11), "customer": customer()},
    )
    assert anyone.json()["price_minor"] == 1_000_000
    # From the panel, the professional booked decides.
    panel = await client.post(
        "/api/bookings",
        json={
            "service_id": service["id"],
            "resource_id": julian,
            "starts_at": at(day, 12),
            "customer": customer(),
        },
    )
    assert panel.json()["price_minor"] == 1_500_000

    # A professional who doesn't do the service can't have a price for it.
    third = (
        await client.post("/api/resources", json={"name": "Ana", "kind": "Profesional"})
    ).json()
    refused = await client.put(
        prices_url, json={"prices": [{"resource_id": third["id"], "price_minor": 1}]}
    )
    assert refused.status_code == 422
    assert refused.json()["detail"] == "unknown_resource"
    # A copy of the service keeps them.
    copy = (await client.post(f"/api/services/{service['id']}/duplicate")).json()
    assert (await client.get(f"/api/services/{copy['id']}/resource-prices")).json() == saved.json()
    # Emptying the list takes them off.
    assert (await client.put(prices_url, json={"prices": []})).json() == []
