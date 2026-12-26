from datetime import datetime, timedelta

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, book, customer, set_up_business


async def test_the_report_shows_the_most_booked_hours(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    later = day + timedelta(days=7)
    await book(other_client, setup, at(day, 10))
    await book(other_client, setup, at(later, 10))
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    other = await other_client.post(
        url,
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 9),
            "customer": customer(full_name="Otra", phone="1155550999"),
        },
    )
    created = other.json()
    await other_client.post(f"/api/public/bookings/{created['manage_token']}/cancel")
    report = (
        await client.get("/api/reports", params={"from": day.isoformat(), "to": later.isoformat()})
    ).json()
    # Both at 10 on the same weekday; the cancelled one at 9 doesn't count.
    assert report["busy_hours"] == [{"weekday": day.weekday(), "hour": 10, "bookings": 2}]
    assert datetime.fromisoformat(at(day, 10)).astimezone(TZ).hour == 10
