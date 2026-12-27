from datetime import datetime

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, book, customer, set_up_business


async def test_the_agenda_says_how_many_times_each_customer_came(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 11))
    agenda = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert [b["visits_before"] for b in agenda] == [0, 0]
    await client.post(f"/api/bookings/{agenda[0]['id']}/status", json={"status": "completed"})
    await client.patch(
        f"/api/customers/{agenda[0]['customer']['id']}", json={"birthday": f"{day:%m-%d}"}
    )
    agenda = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert [b["visits_before"] for b in agenda] == [0, 1]
    assert agenda[1]["customer"]["birth_month"] == day.month
    assert agenda[1]["customer"]["birth_day"] == day.day


async def test_the_report_adds_tickets_weekdays_lead_times_reasons_products_and_expenses(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 11),
            "customer": customer(full_name="Luis Díaz", phone="+54 9 11 5555-1111"),
        },
    )
    agenda = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(f"/api/bookings/{agenda[0]['id']}/status", json={"status": "completed"})
    await client.post(
        f"/api/bookings/{agenda[1]['id']}/status",
        json={"status": "cancelled", "cancel_reason": "Se enfermó"},
    )
    product = (
        await client.post("/api/products", json={"name": "Shampoo", "price_minor": 500_000})
    ).json()
    sold = await client.post(
        "/api/product-sales", json={"product_id": product["id"], "quantity": 2, "method": "cash"}
    )
    assert sold.status_code == 201, sold.text
    today = datetime.now(TZ).date()
    for category, amount in (("Insumos", 100_000), ("Alquiler", 900_000), ("Insumos", 50_000)):
        await client.post(
            "/api/expenses", json={"day": str(today), "category": category, "amount_minor": amount}
        )
    report = (await client.get("/api/reports", params={"from": str(today), "to": str(day)})).json()
    assert report["average_ticket_minor"] == 1_000_000
    assert sum(report["weekdays"]) == 1
    assert report["weekdays"][day.weekday()] == 1
    assert report["average_lead_hours"] > 24 * 6
    assert report["cancel_reasons"] == [{"reason": "Se enfermó", "count": 1}]
    assert report["products"] == [
        {
            "product_id": product["id"],
            "name": "Shampoo",
            "quantity": 2,
            "revenue_minor": 1_000_000,
            "margin_minor": None,
        }
    ]
    assert report["expense_categories"] == [
        {"category": "Alquiler", "amount_minor": 900_000},
        {"category": "Insumos", "amount_minor": 150_000},
    ]
