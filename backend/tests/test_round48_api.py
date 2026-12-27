from datetime import date, timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_instagram_supplier_last_professional_and_due_back(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    pro = await client.patch(
        f"/api/resources/{setup['resource_id']}", json={"instagram": "rosa.pelu"}
    )
    assert pro.json()["instagram"] == "rosa.pelu"
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["resources"][0]["instagram"] == "rosa.pelu"
    product = await client.post(
        "/api/products", json={"name": "Gel", "price_minor": 1, "supplier": "Distribuidora Sur"}
    )
    assert product.json()["supplier"] == "Distribuidora Sur"
    await client.patch(f"/api/services/{setup['service']['id']}", json={"rebook_days": 30})
    day = a_week_ahead()
    made = await book(other_client, setup, at(day, 9))
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
    ana = (await client.get("/api/customers")).json()[0]
    detail = (await client.get(f"/api/customers/{ana['id']}")).json()
    assert detail["last_resource_name"] == "Rosa"
    assert detail["due_back_on"] == str(day + timedelta(days=30))


async def test_tips_no_show_rate_and_days_between_visits(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    ids = []
    for offset, hour in ((0, 9), (10, 9), (10, 11)):
        made = await book(other_client, setup, at(day + timedelta(days=offset), hour))
        found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
        ids.append(found[0]["id"])
    await client.post(f"/api/bookings/{ids[0]}/status", json={"status": "completed"})
    await client.post(f"/api/bookings/{ids[1]}/status", json={"status": "completed"})
    await client.post(f"/api/bookings/{ids[2]}/status", json={"status": "no_show"})
    await client.post(
        f"/api/bookings/{ids[0]}/counter-payments",
        json={"method": "cash", "amount_minor": 1_000_000, "tip_minor": 50_000},
    )
    span = {"from": str(date.today() - timedelta(days=1)), "to": str(day + timedelta(days=11))}
    report = (await client.get("/api/reports", params=span)).json()
    pro = report["resources"][0]
    assert pro["tips_minor"] == 50_000
    assert pro["no_show_rate"] == round(1 / 3, 3)
    assert report["average_days_between_visits"] == 10.0
