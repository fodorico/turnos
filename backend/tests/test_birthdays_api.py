from datetime import date, datetime, timedelta
from typing import Any

from httpx import AsyncClient

from app.notify import next_birthday
from tests.helpers import TZ, a_week_ahead, at, customer, set_up_business


def test_february_29_falls_on_the_28th_in_other_years() -> None:
    assert next_birthday(2, 29, date(2027, 1, 10)) == date(2027, 2, 28)
    assert next_birthday(2, 29, date(2028, 1, 10)) == date(2028, 2, 29)
    assert next_birthday(1, 5, date(2027, 1, 10)) == date(2028, 1, 5)
    assert next_birthday(1, 10, date(2027, 1, 10)) == date(2027, 1, 10)


async def test_customers_who_accept_promotions_get_a_birthday_greeting(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead(), 9),
            "customer": customer(accepts_marketing=True),
        },
    )
    [ana] = (await client.get("/api/customers")).json()
    business = (await client.patch("/api/business", json={"birthday_greeting": True})).json()
    assert business["birthday_greeting"] is True
    soon = datetime.now(TZ).date() + timedelta(days=3)
    updated = await client.patch(f"/api/customers/{ana['id']}", json={"birthday": f"{soon:%m-%d}"})
    assert updated.status_code == 200, updated.text
    assert updated.json()["birthday"] == f"{soon:%m-%d}"
    upcoming = (await client.get("/api/customers/birthdays")).json()
    assert upcoming == [
        {
            "customer_id": ana["id"],
            "full_name": "Ana Gómez",
            "birthday": f"{soon:%m-%d}",
            "days_until": 3,
        }
    ]

    def greetings(outbox: list[dict[str, Any]]) -> list[dict[str, Any]]:
        return [m for m in outbox if m["kind"] == "birthday"]

    [greeting] = greetings((await client.get("/api/notifications")).json())
    assert greeting["status"] == "scheduled"
    sent_at = datetime.fromisoformat(greeting["send_at"]).astimezone(TZ)
    assert (sent_at.date(), sent_at.hour) == (soon, 10)
    assert "Ana Gómez" in greeting["body"]

    await client.patch(
        "/api/business", json={"birthday_message": "¡Feliz cumple, {nombre}! Tenés 10% off."}
    )
    outbox = greetings((await client.get("/api/notifications")).json())
    assert sorted(m["status"] for m in outbox) == ["cancelled", "scheduled"]
    assert any(m["body"] == "¡Feliz cumple, Ana Gómez! Tenés 10% off." for m in outbox)

    # Without consent to promotions there's no greeting.
    await client.patch(f"/api/customers/{ana['id']}", json={"accepts_marketing": False})
    outbox = greetings((await client.get("/api/notifications")).json())
    assert all(m["status"] == "cancelled" for m in outbox)


async def test_a_birthday_must_be_a_real_date(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead(), 9),
            "customer": customer(),
        },
    )
    [ana] = (await client.get("/api/customers")).json()
    url = f"/api/customers/{ana['id']}"
    assert (await client.patch(url, json={"birthday": "02-30"})).status_code == 422
    assert (await client.patch(url, json={"birthday": "2-3"})).status_code == 422
    assert (await client.patch(url, json={"birthday": "02-29"})).json()["birthday"] == "02-29"
    assert (await client.patch(url, json={"birthday": ""})).json()["birthday"] is None
