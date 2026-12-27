from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def pay_reference(booking: dict[str, object]) -> str:
    return str(booking["checkout_url"]).split("/pagar/")[1].split("?")[0]


async def test_kept_deposit_includes_and_professional_dates(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    service_id = setup["service"]["id"]
    saved = await client.patch(
        f"/api/services/{service_id}",
        json={"deposit_non_refundable": True, "includes": ["Lavado", "Secado"]},
    )
    assert saved.json()["includes"] == ["Lavado", "Secado"]
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["deposit_non_refundable"] is True
    assert page["services"][0]["includes"] == ["Lavado", "Secado"]
    day = a_week_ahead()
    made = await book(other_client, setup, at(day, 9))
    await other_client.post(f"/api/payments/mock/{pay_reference(made)}", json={"approved": True})
    view = (await other_client.get(f"/api/public/bookings/{made['manage_token']}")).json()
    assert view["refund_if_cancelled"] is False
    cancelled = (
        await other_client.post(f"/api/public/bookings/{made['manage_token']}/cancel")
    ).json()
    assert cancelled["status"] == "cancelled" and cancelled["refund_due"] is False
    later = (day + timedelta(days=3)).isoformat()
    pro = await client.patch(
        f"/api/resources/{setup['resource_id']}", json={"available_from": later}
    )
    assert pro.json()["available_from"] == later
    free = (
        await other_client.get(
            f"/api/public/businesses/{setup['slug']}/availability",
            params={"service_id": service_id, "day": str(day)},
        )
    ).json()["slots"]
    assert free == []
    reopened = await client.patch(
        f"/api/resources/{setup['resource_id']}", json={"available_from": None}
    )
    assert reopened.json()["available_from"] is None


async def test_welcome_discount_coupon_cap_categories_and_tags(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"first_visit_percent": 10})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["first_visit_percent"] == 10
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    day = a_week_ahead()
    first = await other_client.post(
        url,
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 9),
            "customer": customer(),
        },
    )
    assert first.json()["price_minor"] == 900_000, first.text
    await client.patch("/api/business", json={"first_visit_percent": 0})
    await client.post(
        "/api/coupons",
        json={"code": "TOPE", "kind": "percent", "value": 50, "max_discount_minor": 100_000},
    )
    capped = await other_client.post(
        url,
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 11),
            "customer": customer(),
            "coupon_code": "TOPE",
        },
    )
    assert capped.json()["price_minor"] == 900_000, capped.text
    product = (
        await client.post(
            "/api/products", json={"name": "Gel", "price_minor": 50_000, "category": "Peinado"}
        )
    ).json()
    assert product["category"] == "Peinado"
    await client.post("/api/product-sales", json={"product_id": product["id"], "method": "cash"})
    found = (await client.get("/api/bookings/search", params={"q": "Ana"})).json()
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
    ana = (await client.get("/api/customers")).json()[0]
    await client.patch(f"/api/customers/{ana['id']}", json={"tags": ["vip"]})
    span = {"from": str(day - timedelta(days=20)), "to": str(day + timedelta(days=5))}
    report = (await client.get("/api/reports", params=span)).json()
    assert report["tags"] == [{"reason": "vip", "count": 1}]
    assert report["product_categories"][0]["category"] == "Peinado"


async def test_waitlist_keeps_waiting_for_another_part_of_the_day(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    made = await book(other_client, setup, at(day, 9))
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/waitlist",
        json={
            "service_id": setup["service"]["id"],
            "day": day.isoformat(),
            "customer": customer(full_name="Bruno", phone="1155550002"),
            "part_of_day": "afternoon",
        },
    )
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "cancelled"})
    [entry] = (await client.get("/api/waitlist")).json()
    assert entry["notified_at"] is None
