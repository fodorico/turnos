from httpx import AsyncClient

from app.api.insights import by_category
from app.schemas import ServiceReport
from tests.helpers import a_week_ahead, at, book, set_up_business


def test_services_add_up_by_category() -> None:
    rows = [
        ServiceReport(service_id=1, name="Corte", bookings=3, completed=2, revenue_minor=200),
        ServiceReport(service_id=2, name="Color", bookings=1, completed=1, revenue_minor=500),
        ServiceReport(service_id=3, name="Brushing", bookings=2, completed=2, revenue_minor=100),
        ServiceReport(service_id=4, name="Otro", bookings=1, completed=0, revenue_minor=0),
    ]
    categories = {1: "Cortes", 2: "Color", 3: "Cortes", 4: ""}
    got = [
        (c.category, c.bookings, c.completed, c.revenue_minor)
        for c in by_category(rows, categories)
    ]
    assert got == [("Color", 1, 1, 500), ("Cortes", 5, 4, 300), ("", 1, 0, 0)]
    assert by_category(rows, {}) == []


async def test_the_report_adds_up_revenue_by_category(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    [item] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(f"/api/bookings/{item['id']}/status", json={"status": "completed"})
    params = {"from": day.isoformat(), "to": day.isoformat()}
    assert (await client.get("/api/reports", params=params)).json()["categories"] == []
    await client.patch(f"/api/services/{setup['service']['id']}", json={"category": "Cortes"})
    report = (await client.get("/api/reports", params=params)).json()
    assert report["categories"] == [
        {"category": "Cortes", "bookings": 1, "completed": 1, "revenue_minor": item["price_minor"]}
    ]
