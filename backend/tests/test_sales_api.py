from datetime import UTC, date, datetime, timedelta
from typing import Any

from httpx import AsyncClient
from sqlalchemy import update
from sqlalchemy.ext.asyncio import AsyncEngine

from app.models import Booking
from tests.helpers import a_week_ahead, at, customer, set_up_business


async def _book(client: AsyncClient, setup: dict[str, Any], starts_at: str, **extra: Any) -> Any:
    return await client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": starts_at,
            "customer": customer(),
            **extra,
        },
    )


async def test_a_coupon_lowers_the_price_and_the_deposit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    created = await client.post(
        "/api/coupons", json={"code": "verano20", "kind": "percent", "value": 20, "max_uses": 1}
    )
    assert created.status_code == 201, created.text
    assert created.json()["code"] == "VERANO20"
    quote = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/quote",
        json={"service_id": setup["service"]["id"], "coupon_code": "Verano20"},
    )
    assert quote.json() == {
        "price_minor": 800_000,
        "discount_minor": 200_000,
        "deposit_minor": 240_000,
        "gift_card_minor": 0,
        "to_pay_minor": 240_000,
        "gift_card_balance_minor": None,
        "extras_minor": 0,
        "adjustment_minor": 0,
        "rule_name": "",
        "extra_minutes": 0,
        "last_minute": False,
    }
    day = a_week_ahead()
    booked = await _book(other_client, setup, at(day, 9), coupon_code="verano20")
    assert booked.status_code == 201, booked.text
    assert booked.json()["price_minor"] == 800_000
    assert booked.json()["deposit_minor"] == 240_000
    used_up = await _book(other_client, setup, at(day, 10), coupon_code="verano20")
    assert used_up.status_code == 422
    assert used_up.json()["detail"] == "invalid_coupon"
    # Cancelling gives the use back.
    await other_client.post(f"/api/public/bookings/{booked.json()['manage_token']}/cancel")
    assert (await client.get("/api/coupons")).json()[0]["uses"] == 0


async def test_a_coupon_past_its_date_or_off_doesnt_work(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    yesterday = (date.today() - timedelta(days=2)).isoformat()
    await client.post(
        "/api/coupons",
        json={"code": "VIEJO", "kind": "fixed", "value": 1000, "valid_until": yesterday},
    )
    off = (
        await client.post("/api/coupons", json={"code": "APAGADO", "kind": "fixed", "value": 1000})
    ).json()
    await client.patch(f"/api/coupons/{off['id']}", json={"is_active": False})
    for code in ("VIEJO", "APAGADO", "NOEXISTE"):
        response = await _book(other_client, setup, at(a_week_ahead(), 9), coupon_code=code)
        assert response.json()["detail"] == "invalid_coupon", code
    taken = await client.post("/api/coupons", json={"code": "viejo", "kind": "fixed", "value": 1})
    assert taken.status_code == 409


async def test_a_package_session_books_without_a_deposit_and_comes_back_on_cancel(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    package = (
        await client.post(
            "/api/packages",
            json={
                "name": "4 cortes",
                "service_ids": [setup["service"]["id"]],
                "sessions": 4,
                "price_minor": 3_500_000,
            },
        )
    ).json()
    day = a_week_ahead()
    first = await _book(other_client, setup, at(day, 9))
    customer_id = (await client.get("/api/customers")).json()[0]["id"]
    nothing = await _book(other_client, setup, at(day, 10), use_package=True)
    assert nothing.json()["detail"] == "no_package"
    sold = await client.post(
        f"/api/customers/{customer_id}/packages", json={"package_id": package["id"]}
    )
    assert sold.status_code == 201, sold.text
    assert sold.json()["sessions_left"] == 4
    with_package = await _book(other_client, setup, at(day, 11), use_package=True)
    assert with_package.status_code == 201, with_package.text
    body = with_package.json()
    assert body["status"] == "confirmed"
    assert body["deposit_minor"] == 0
    assert body["paid_with_package"] is True
    owned = (await client.get(f"/api/customers/{customer_id}/packages")).json()
    assert owned[0]["sessions_left"] == 3
    await other_client.post(f"/api/public/bookings/{body['manage_token']}/cancel")
    assert (await client.get(f"/api/customers/{customer_id}/packages")).json()[0][
        "sessions_left"
    ] == 4
    assert first.status_code == 201


async def test_a_gift_card_pays_the_deposit(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client)
    card = (
        await client.post("/api/gift-cards", json={"amount_minor": 500_000, "recipient": "Ana"})
    ).json()
    assert len(card["code"]) == 14
    quote = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/quote",
        json={"service_id": setup["service"]["id"], "gift_card_code": card["code"]},
    )
    assert quote.json()["to_pay_minor"] == 0
    assert quote.json()["gift_card_balance_minor"] == 500_000
    day = a_week_ahead()
    # $3.000 deposit, all paid by the card: confirmed at once.
    covered = await _book(other_client, setup, at(day, 9), gift_card_code=card["code"].lower())
    assert covered.status_code == 201, covered.text
    assert covered.json()["status"] == "confirmed"
    assert covered.json()["deposit_paid"] is True
    assert covered.json()["gift_card_minor"] == 300_000
    # $2.000 left on the card: the rest goes to the checkout.
    partial = await _book(other_client, setup, at(day, 10), gift_card_code=card["code"])
    assert partial.json()["status"] == "pending_deposit"
    assert partial.json()["gift_card_minor"] == 200_000
    reference = partial.json()["checkout_url"].split("/pagar/")[1].split("?")[0]
    payment = (await other_client.get(f"/api/payments/mock/{reference}")).json()
    assert payment["amount_minor"] == 100_000
    empty = await _book(other_client, setup, at(day, 11), gift_card_code=card["code"])
    assert empty.json()["detail"] == "invalid_gift_card"
    # Cancelling gives the card its amount back, and there's no money to return.
    cancelled = await other_client.post(
        f"/api/public/bookings/{covered.json()['manage_token']}/cancel"
    )
    assert cancelled.json()["refund_due"] is False
    assert (await client.get("/api/gift-cards")).json()[0]["balance_minor"] == 300_000


async def test_staff_cant_create_sales_and_other_businesses_dont_see_them(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    await set_up_business(client)
    await client.post("/api/coupons", json={"code": "UNO", "kind": "fixed", "value": 100})
    await client.post(
        "/api/staff",
        json={
            "email": "julian@example.com",
            "full_name": "Julián",
            "password": "correct horse battery",
        },
    )
    await other_client.post(
        "/api/auth/login", json={"email": "julian@example.com", "password": "correct horse battery"}
    )
    assert (
        await other_client.post("/api/coupons", json={"code": "DOS", "kind": "fixed", "value": 1})
    ).status_code == 403
    assert (
        await other_client.post("/api/gift-cards", json={"amount_minor": 100})
    ).status_code == 403
    assert len((await other_client.get("/api/coupons")).json()) == 1


async def test_an_unpaid_hold_that_runs_out_gives_the_codes_back(
    client: AsyncClient, other_client: AsyncClient, engine: AsyncEngine
) -> None:
    setup = await set_up_business(client)
    await client.post(
        "/api/coupons", json={"code": "UNAVEZ", "kind": "fixed", "value": 1000, "max_uses": 1}
    )
    card = (await client.post("/api/gift-cards", json={"amount_minor": 100_000})).json()
    booked = await _book(
        other_client,
        setup,
        at(a_week_ahead(), 9),
        coupon_code="UNAVEZ",
        gift_card_code=card["code"],
    )
    assert booked.json()["status"] == "pending_deposit"
    async with engine.begin() as connection:
        await connection.execute(
            update(Booking).values(hold_expires_at=datetime.now(UTC) - timedelta(minutes=1))
        )
    mine = await other_client.get(f"/api/public/bookings/{booked.json()['manage_token']}")
    assert mine.json()["status"] == "expired"
    assert (await client.get("/api/coupons")).json()[0]["uses"] == 0
    assert (await client.get("/api/gift-cards")).json()[0]["balance_minor"] == 100_000
