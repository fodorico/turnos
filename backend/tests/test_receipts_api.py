from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


def pay_reference(booking: dict[str, object]) -> str:
    url = str(booking["checkout_url"])
    return url.split("/pagar/")[1].split("?")[0]


async def test_a_customer_pays_the_whole_price_online(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    url = f"/api/public/businesses/{setup['slug']}"
    day = a_week_ahead()
    body = {
        "service_id": setup["service"]["id"],
        "starts_at": at(day, 9),
        "customer": customer(),
        "pay_in_full": True,
    }
    off = await other_client.post(f"{url}/bookings", json=body)
    assert off.status_code == 422
    assert off.json()["detail"] == "full_payment_off"
    await client.patch("/api/business", json={"allow_full_payment": True})
    assert (await other_client.get(url)).json()["allow_full_payment"] is True
    quote = (
        await other_client.post(
            f"{url}/quote", json={"service_id": setup["service"]["id"], "pay_in_full": True}
        )
    ).json()
    assert quote["deposit_minor"] == 1_000_000
    assert quote["to_pay_minor"] == 1_000_000
    booked = await other_client.post(f"{url}/bookings", json=body)
    assert booked.status_code == 201, booked.text
    booking = booked.json()
    assert booking["paid_in_full"] is True
    assert booking["deposit_minor"] == 1_000_000
    reference = pay_reference(booking)
    checkout = (await other_client.get(f"/api/payments/mock/{reference}")).json()
    assert checkout["amount_minor"] == 1_000_000
    assert checkout["paid_in_full"] is True
    await other_client.post(f"/api/payments/mock/{reference}", json={"approved": True})
    token = booking["manage_token"]
    receipt = (await other_client.get(f"/api/public/bookings/{token}/receipt")).json()
    assert receipt["status"] == "confirmed"
    assert receipt["paid_online_minor"] == 1_000_000
    assert receipt["due_minor"] == 0
    assert len(receipt["payments"]) == 1


async def test_the_receipt_adds_up_extras_rules_and_coupons(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    service_id = setup["service"]["id"]
    day = a_week_ahead()
    wash = (
        await client.post(
            f"/api/services/{service_id}/extras",
            json={"name": "Lavado", "price_minor": 200_000, "minutes": 0},
        )
    ).json()
    await client.post(
        "/api/price-rules",
        json={
            "name": "Mañanas",
            "weekdays": [day.weekday()],
            "starts": "09:00",
            "ends": "11:00",
            "percent": -20,
        },
    )
    await client.post("/api/coupons", json={"code": "PROMO", "kind": "fixed", "value": 100_000})
    url = f"/api/public/businesses/{setup['slug']}"
    booked = (
        await other_client.post(
            f"{url}/bookings",
            json={
                "service_id": service_id,
                "starts_at": at(day, 10),
                "customer": customer(),
                "extra_ids": [wash["id"]],
                "coupon_code": "promo",
            },
        )
    ).json()
    # 10.000 - 20 % + 2.000 - 1.000
    assert booked["price_minor"] == 900_000
    await other_client.post(f"/api/payments/mock/{pay_reference(booked)}", json={"approved": True})
    receipt = (
        await other_client.get(f"/api/public/bookings/{booked['manage_token']}/receipt")
    ).json()
    assert [(line["label"], line["amount_minor"]) for line in receipt["lines"]] == [
        ("Corte", 1_000_000),
        ("Lavado", 200_000),
        ("Precio por horario", -200_000),
        ("Cupón PROMO", -100_000),
    ]
    assert sum(line["amount_minor"] for line in receipt["lines"]) == receipt["price_minor"]
    assert receipt["paid_online_minor"] == 270_000
    assert receipt["due_minor"] == 630_000
    business = (await client.get("/api/business")).json()
    assert receipt["number"].startswith(f"{business['id']}-")
    bookings = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    from_panel = (await client.get(f"/api/bookings/{bookings[0]['id']}/receipt")).json()
    assert from_panel["number"] == receipt["number"]
    assert (await other_client.get(f"/api/bookings/{bookings[0]['id']}/receipt")).status_code == 401
