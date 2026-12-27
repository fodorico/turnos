from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_the_report_counts_customers_who_came_back(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    first_day = a_week_ahead()
    second_day = first_day + timedelta(days=7)
    await book(other_client, setup, at(first_day, 9))
    await book(other_client, setup, at(second_day, 9))
    other = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(second_day, 11),
            "customer": customer(full_name="Otra Persona", phone="+54 9 11 5555-0002"),
        },
    )
    assert other.status_code == 201, other.text
    for day in (first_day, second_day):
        items = (
            await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
        ).json()
        for item in items:
            await client.post(f"/api/bookings/{item['id']}/status", json={"status": "completed"})
    params = {"from": second_day.isoformat(), "to": second_day.isoformat()}
    report = (await client.get("/api/reports", params=params)).json()
    assert report["customers_came"] == 2
    assert report["returning_customers"] == 1
    first = (
        await client.get(
            "/api/reports", params={"from": first_day.isoformat(), "to": first_day.isoformat()}
        )
    ).json()
    assert (first["customers_came"], first["returning_customers"]) == (1, 0)
