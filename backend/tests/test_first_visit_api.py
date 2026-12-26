from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_a_first_visit_service_takes_only_new_customers(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    updated = await client.patch(
        f"/api/services/{service['id']}", json={"new_customers_only": True}
    )
    assert updated.json()["new_customers_only"] is True
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["new_customers_only"] is True
    day = a_week_ahead()
    # Someone new books it.
    await book(other_client, setup, at(day, 9))
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    again = await other_client.post(
        url, json={"service_id": service["id"], "starts_at": at(day, 11), "customer": customer()}
    )
    assert again.status_code == 403
    assert again.json()["detail"] == "new_customers_only"
    other = await other_client.post(
        url,
        json={
            "service_id": service["id"],
            "starts_at": at(day, 11),
            "customer": customer(full_name="Nueva", phone="1155550444"),
        },
    )
    assert other.status_code == 201, other.text


async def test_a_cancelled_booking_still_counts_as_new(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    await client.patch(f"/api/services/{service['id']}", json={"new_customers_only": True})
    first = await book(other_client, setup, at(a_week_ahead(), 9))
    await other_client.post(f"/api/public/bookings/{first['manage_token']}/cancel")
    await book(other_client, setup, at(a_week_ahead(), 10))
