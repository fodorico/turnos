from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_a_customer_books_at_most_the_limit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    business = (await client.patch("/api/business", json={"max_active_bookings": 2})).json()
    assert business["max_active_bookings"] == 2
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 10))
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    third = {"service_id": setup["service"]["id"], "starts_at": at(day, 11), "customer": customer()}
    response = await other_client.post(url, json=third)
    assert response.status_code == 409
    assert response.json()["detail"] == "too_many_bookings"
    # Someone else can still book.
    someone = customer(full_name="Otra Persona", phone="1155550123")
    other = await other_client.post(url, json={**third, "customer": someone})
    assert other.status_code == 201, other.text
    # Once one is cancelled, there is room again.
    cancelled = await other_client.post(f"/api/public/bookings/{first['manage_token']}/cancel")
    assert cancelled.status_code == 200, cancelled.text
    again = await other_client.post(url, json={**third, "starts_at": at(day, 12)})
    assert again.status_code == 201, again.text


async def test_the_limit_is_off_by_default_and_checked(client: AsyncClient) -> None:
    await set_up_business(client)
    assert (await client.get("/api/business")).json()["max_active_bookings"] == 0
    response = await client.patch("/api/business", json={"max_active_bookings": 51})
    assert response.status_code == 422
