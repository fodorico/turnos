from httpx import AsyncClient

from tests.helpers import set_up_business, sign_up


async def test_products_sold_at_the_counter_count_in_the_days_cash(client: AsyncClient) -> None:
    await set_up_business(client)
    created = await client.post(
        "/api/products", json={"name": "Shampoo", "price_minor": 800_000, "stock": 2}
    )
    assert created.status_code == 201, created.text
    shampoo = created.json()
    assert shampoo["stock"] == 2
    sold = await client.post(
        "/api/product-sales", json={"product_id": shampoo["id"], "method": "cash"}
    )
    assert sold.status_code == 201, sold.text
    assert sold.json()["unit_price_minor"] == 800_000
    too_many = await client.post(
        "/api/product-sales", json={"product_id": shampoo["id"], "quantity": 2, "method": "card"}
    )
    assert too_many.status_code == 409
    assert too_many.json()["detail"] == "out_of_stock"
    [listed] = (await client.get("/api/products")).json()
    assert listed["stock"] == 1

    # A product without stock counting never runs out.
    gel = (await client.post("/api/products", json={"name": "Gel", "price_minor": 300_000})).json()
    assert gel["stock"] is None
    await client.post(
        "/api/product-sales", json={"product_id": gel["id"], "quantity": 3, "method": "card"}
    )
    cash = (await client.get("/api/cash")).json()
    assert cash["products_minor"] == 800_000 + 3 * 300_000
    assert cash["total_minor"] == cash["products_minor"]
    methods = {m["method"]: m["amount_minor"] for m in cash["methods"]}
    assert methods == {"cash": 800_000, "card": 900_000}
    assert len(cash["sales"]) == 2

    # Undoing a sale puts the units back.
    await client.delete(f"/api/product-sales/{sold.json()['id']}")
    [shampoo_now] = [
        p for p in (await client.get("/api/products")).json() if p["name"] == "Shampoo"
    ]
    assert shampoo_now["stock"] == 2
    assert (await client.get("/api/cash")).json()["products_minor"] == 900_000

    # A price change doesn't rewrite what was sold; a product turned off can't be sold.
    await client.patch(f"/api/products/{gel['id']}", json={"price_minor": 1, "is_active": False})
    assert (await client.get("/api/cash")).json()["products_minor"] == 900_000
    off = await client.post("/api/product-sales", json={"product_id": gel["id"], "method": "cash"})
    assert off.status_code == 409
    assert off.json()["detail"] == "product_inactive"
    untracked = await client.patch(f"/api/products/{shampoo['id']}", json={"track_stock": False})
    assert untracked.json()["stock"] is None


async def test_another_business_cant_sell_or_see_products(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    await set_up_business(client)
    product = (
        await client.post("/api/products", json={"name": "Agua", "price_minor": 100_000})
    ).json()
    await sign_up(other_client, email="other@example.com")
    assert (await other_client.get("/api/products")).json() == []
    sale = await other_client.post(
        "/api/product-sales", json={"product_id": product["id"], "method": "cash"}
    )
    assert sale.status_code == 404
