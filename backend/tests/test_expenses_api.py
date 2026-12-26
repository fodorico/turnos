from datetime import datetime, timedelta

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, book, set_up_business, sign_up


async def test_expenses_lower_the_day_and_the_range(client: AsyncClient) -> None:
    await set_up_business(client)
    today = datetime.now(TZ).date()
    yesterday = today - timedelta(days=1)
    product = (
        await client.post("/api/products", json={"name": "Shampoo", "price_minor": 1_000_000})
    ).json()
    await client.post("/api/product-sales", json={"product_id": product["id"], "method": "cash"})
    rent = await client.post(
        "/api/expenses",
        json={"day": today.isoformat(), "category": "Alquiler", "amount_minor": 300_000},
    )
    assert rent.status_code == 201, rent.text
    assert rent.json()["method"] == "cash"
    await client.post(
        "/api/expenses",
        json={
            "day": yesterday.isoformat(),
            "category": "Insumos",
            "description": "Tinturas",
            "amount_minor": 200_000,
            "method": "transfer",
        },
    )
    cash = (await client.get("/api/cash")).json()
    assert cash["expenses_minor"] == 300_000
    assert cash["net_minor"] == 1_000_000 - 300_000
    assert [e["category"] for e in cash["expenses"]] == ["Alquiler"]

    params = {"from": yesterday.isoformat(), "to": today.isoformat()}
    listed = (await client.get("/api/expenses", params=params)).json()
    assert [e["category"] for e in listed] == ["Alquiler", "Insumos"]
    result = (await client.get("/api/results", params=params)).json()
    assert result["from"] == yesterday.isoformat()
    assert result["income_minor"] == 1_000_000
    assert result["expenses_minor"] == 500_000
    assert result["net_minor"] == 500_000
    assert result["categories"] == [
        {"category": "Alquiler", "amount_minor": 300_000},
        {"category": "Insumos", "amount_minor": 200_000},
    ]
    assert result["days"] == [
        {"day": yesterday.isoformat(), "income_minor": 0, "expenses_minor": 200_000},
        {"day": today.isoformat(), "income_minor": 1_000_000, "expenses_minor": 300_000},
    ]

    await client.delete(f"/api/expenses/{rent.json()['id']}")
    assert (await client.get("/api/cash")).json()["net_minor"] == 1_000_000
    backwards = await client.get(
        "/api/results", params={"from": today.isoformat(), "to": yesterday.isoformat()}
    )
    assert backwards.status_code == 422


async def test_expenses_stay_with_their_business(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    await set_up_business(client)
    today = datetime.now(TZ).date().isoformat()
    spent = (
        await client.post(
            "/api/expenses", json={"day": today, "category": "Luz", "amount_minor": 50_000}
        )
    ).json()
    await sign_up(other_client, email="other@example.com")
    assert (
        await other_client.get("/api/expenses", params={"from": today, "to": today})
    ).json() == []
    assert (await other_client.delete(f"/api/expenses/{spent['id']}")).status_code == 404
    zero = await client.post(
        "/api/expenses", json={"day": today, "category": "Luz", "amount_minor": 0}
    )
    assert zero.status_code == 422


async def test_the_cash_exports_to_csv(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    today = datetime.now(TZ).date()
    created = await book(other_client, setup, at(a_week_ahead(), 9))
    day = a_week_ahead()
    [booking] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(
        f"/api/bookings/{booking['id']}/counter-payments",
        json={"method": "card", "amount_minor": 1_000_000, "tip_minor": 50_000},
    )
    gel = (await client.post("/api/products", json={"name": "=Gel", "price_minor": 300_000})).json()
    await client.post(
        "/api/product-sales", json={"product_id": gel["id"], "quantity": 2, "method": "cash"}
    )
    await client.post(
        "/api/expenses",
        json={"day": today.isoformat(), "category": "Alquiler", "amount_minor": 400_000},
    )
    response = await client.get(
        "/api/cash/export.csv", params={"from": today.isoformat(), "to": today.isoformat()}
    )
    assert response.status_code == 200
    assert response.headers["content-type"].startswith("text/csv")
    lines = response.text.lstrip("\ufeff").strip().splitlines()
    assert lines[0] == "fecha,hora,tipo,medio,detalle,ingreso,gasto,propina"
    body = lines[1:]
    assert body[0].startswith(f"{today},,gasto,efectivo,Alquiler,,4000.00,")
    assert any(",cobro,tarjeta,Ana Gómez · Corte,10000.00,,500.00" in line for line in body)
    # A product name can't run as a formula in a spreadsheet.
    assert any(",venta,efectivo,'=Gel x2,6000.00,," in line for line in body)
    assert created["status"] == "confirmed"
    other = await other_client.get(
        "/api/cash/export.csv", params={"from": today.isoformat(), "to": today.isoformat()}
    )
    assert other.status_code in (401, 403)
