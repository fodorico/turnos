from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": customer(),
        **fields,
    }


async def test_todos(client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    made = await client.post(
        "/api/todos",
        json={"text": "Pedir shampoo", "resource_id": setup["resource_id"], "due_on": "2099-01-02"},
    )
    assert made.status_code == 201, made.text
    await client.post("/api/todos", json={"text": "Llamar al plomero"})
    listed = (await client.get("/api/todos")).json()
    assert [t["text"] for t in listed] == ["Pedir shampoo", "Llamar al plomero"]
    done = await client.patch(f"/api/todos/{made.json()['id']}", json={"done": True})
    assert done.json()["done_at"] is not None
    listed = (await client.get("/api/todos")).json()
    assert [t["text"] for t in listed] == ["Llamar al plomero", "Pedir shampoo"]
    gone = await client.delete(f"/api/todos/{made.json()['id']}")
    assert gone.status_code == 204
    bad = await client.post("/api/todos", json={"text": "x", "resource_id": 999_999})
    assert bad.status_code == 404


async def test_full_payment_discount_invoice_and_tolerance(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    await client.patch(
        "/api/business",
        json={
            "allow_full_payment": True,
            "full_payment_discount_percent": 10,
            "late_tolerance_minutes": 15,
            "ask_invoice": True,
        },
    )
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["full_payment_discount_percent"] == 10 and page["late_tolerance_minutes"] == 15
    quote = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/quote",
        json={"service_id": setup["service"]["id"], "pay_in_full": True},
    )
    assert quote.json()["price_minor"] == 900_000 and quote.json()["discount_minor"] == 100_000
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    made = await other_client.post(
        url,
        json=body(setup, at(a_week_ahead(), 9), pay_in_full=True, invoice_tax_id="20-12345678-3"),
    )
    assert made.status_code == 201, made.text
    assert made.json()["price_minor"] == 900_000
    found = (await client.get("/api/bookings/search", params={"q": made.json()["code"]})).json()
    assert found[0]["invoice_tax_id"] == "20-12345678-3"


async def test_report_sales_and_search_by_label(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await client.post("/api/coupons", json={"code": "HOLA", "kind": "percent", "value": 10})
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    made = await other_client.post(url, json=body(setup, at(day, 9), coupon_code="hola"))
    assert made.status_code == 201, made.text
    await client.post("/api/gift-cards", json={"amount_minor": 300_000})
    found = (await client.get("/api/bookings/search", params={"q": made.json()["code"]})).json()
    await client.put(f"/api/bookings/{found[0]['id']}/labels", json={"labels": ["Primera"]})
    by_label = (await client.get("/api/bookings/search", params={"q": "prime"})).json()
    assert [b["id"] for b in by_label] == [found[0]["id"]]
    from datetime import datetime

    from tests.helpers import TZ

    today = datetime.now(TZ).date()
    report = (await client.get("/api/reports", params={"from": str(today), "to": str(day)})).json()
    assert report["coupons"] == [{"reason": "HOLA", "count": 1}]
    assert report["gift_cards_sold_minor"] == 300_000
    assert report["packages_sold"] == 0
    assert setup["slug"]
