from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_pausing_online_bookings_stops_them_until_turned_back_on(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    page = f"/api/public/businesses/{setup['slug']}"
    assert (await other_client.get(page)).json()["online_paused"] is False
    paused = await client.patch("/api/business", json={"online_paused": True})
    assert paused.status_code == 200, paused.text
    assert paused.json()["online_paused"] is True
    assert (await other_client.get(page)).json()["online_paused"] is True
    day = a_week_ahead()
    refused = await other_client.post(
        f"{page}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 9),
            "customer": customer(),
        },
    )
    assert refused.status_code == 409
    assert refused.json()["detail"] == "online_paused"
    # The business still books from the app while online bookings are paused.
    own = await client.post(
        "/api/bookings",
        json={
            "service_id": setup["service"]["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(day, 10),
            "customer": customer(full_name="Luis Díaz", phone="+54 9 11 5555-1111"),
        },
    )
    assert own.status_code == 201, own.text
    await client.patch("/api/business", json={"online_paused": False})
    assert (await other_client.get(page)).json()["online_paused"] is False
    await book(other_client, setup, at(day, 11))
