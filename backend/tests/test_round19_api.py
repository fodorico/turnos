from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_the_year_has_each_month(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    booking = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()[0]
    await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "completed"})
    await client.post(
        "/api/expenses", json={"day": str(day), "category": "Insumos", "amount_minor": 100_000}
    )
    year = (await client.get("/api/reports/year", params={"year": day.year})).json()
    assert len(year["months"]) == 12
    month = year["months"][day.month - 1]
    assert (month["bookings"], month["completed"], month["revenue_minor"]) == (1, 1, 1_000_000)
    assert month["expenses_minor"] == 100_000
    assert (await client.get("/api/reports/year", params={"year": 1900})).status_code == 422


async def test_products_warn_when_they_run_out(client: AsyncClient) -> None:
    await set_up_business(client)
    product = (
        await client.post("/api/products", json={"name": "Cera", "price_minor": 100, "stock": 5})
    ).json()
    assert product["low_stock"] is False
    changed = (
        await client.patch(f"/api/products/{product['id']}", json={"low_stock_at": 5})
    ).json()
    assert changed["low_stock"] is True
    off = (await client.patch(f"/api/products/{product['id']}", json={"low_stock_at": 0})).json()
    assert off["low_stock"] is False


async def test_a_scheduled_message_can_be_stopped(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await book(other_client, setup, at(a_week_ahead(), 10))
    messages = (await client.get("/api/notifications")).json()
    reminder = next(m for m in messages if m["status"] == "scheduled")
    sent = next(m for m in messages if m["status"] == "sent")
    stopped = await client.post(f"/api/notifications/{reminder['id']}/cancel")
    assert stopped.status_code == 200, stopped.text
    assert stopped.json()["status"] == "cancelled"
    assert (await client.post(f"/api/notifications/{sent['id']}/cancel")).status_code == 409


async def test_the_page_shows_links_and_how_to_pay(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    saved = await client.patch(
        "/api/business",
        json={
            "website": "https://rosa.example.com",
            "facebook": "peluqueria.rosa",
            "tiktok": "@rosa",
            "accepted_methods": ["cash", "card", "cash"],
        },
    )
    assert saved.status_code == 200, saved.text
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["website"] == "https://rosa.example.com"
    assert page["tiktok"] == "rosa"
    assert page["accepted_methods"] == ["cash", "card"]
    bad = await client.patch("/api/business", json={"website": "javascript:alert(1)"})
    assert bad.status_code == 422


async def test_a_gift_card_balance_is_checked_with_its_code(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    card = (await client.post("/api/gift-cards", json={"amount_minor": 500_000})).json()
    url = f"/api/public/businesses/{setup['slug']}/gift-cards/check"
    found = await other_client.post(url, json={"code": card["code"].lower()})
    assert found.status_code == 200, found.text
    assert found.json()["balance_minor"] == 500_000
    assert found.json()["usable"] is True
    missing = await other_client.post(url, json={"code": "NOPE1234"})
    assert missing.status_code == 404


async def test_packages_about_to_expire_and_tags_renamed_and_sorting(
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
    customers = (await client.get("/api/customers")).json()
    ana = next(c for c in customers if c["full_name"] == "Ana Gómez")
    luis = next(c for c in customers if c["full_name"] == "Luis Díaz")
    package = (
        await client.post(
            "/api/packages",
            json={"name": "Pack 4", "sessions": 4, "price_minor": 1, "valid_days": 10},
        )
    ).json()
    sold = await client.post(
        f"/api/customers/{ana['id']}/packages", json={"package_id": package["id"]}
    )
    assert sold.status_code == 201, sold.text
    soon = (await client.get("/api/packages/expiring", params={"days": 14})).json()
    assert [p["customer_name"] for p in soon] == ["Ana Gómez"]
    assert (await client.get("/api/packages/expiring", params={"days": 5})).json() == []

    await client.patch(f"/api/customers/{ana['id']}", json={"tags": ["vip", "frecuente"]})
    await client.patch(f"/api/customers/{luis['id']}", json={"tags": ["VIP"]})
    renamed = (
        await client.post("/api/customers/tags/rename", json={"tag": "vip", "to": "VIP"})
    ).json()
    assert renamed == {"customers": 1}
    assert (await client.get(f"/api/customers/{ana['id']}")).json()["tags"] == ["VIP", "frecuente"]
    gone = (await client.post("/api/customers/tags/rename", json={"tag": "VIP"})).json()
    assert gone == {"customers": 2}
    assert (await client.get(f"/api/customers/{luis['id']}")).json()["tags"] == []

    agenda = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    luis_booking = next(b for b in agenda if b["customer"]["id"] == luis["id"])
    await client.post(f"/api/bookings/{luis_booking['id']}/status", json={"status": "completed"})
    by_visits = (await client.get("/api/customers", params={"sort": "visits"})).json()
    assert by_visits[0]["full_name"] == "Luis Díaz"
    by_name = (await client.get("/api/customers", params={"sort": "name"})).json()
    assert by_name[0]["full_name"] == "Ana Gómez"
    assert (await client.get("/api/customers", params={"sort": "nope"})).status_code == 422
