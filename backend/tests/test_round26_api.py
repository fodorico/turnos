from datetime import UTC, datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {"service_id": setup["service"]["id"], "starts_at": starts_at, **fields}


async def test_weekly_and_daily_online_caps(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(f"/api/services/{setup['service']['id']}", json={"max_per_week": 1})
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    other_day = day + timedelta(days=1) if day.weekday() < 6 else day - timedelta(days=1)
    week = await other_client.post(url, json=body(setup, at(other_day, 10), customer=customer()))
    assert week.json()["detail"] == "week_limit"
    await client.patch(f"/api/services/{setup['service']['id']}", json={"max_per_week": 0})
    await client.patch("/api/business", json={"daily_online_limit": 1})
    full = await other_client.post(
        url, json=body(setup, at(day, 11), customer=customer(phone="+5491100000555"))
    )
    assert full.json()["detail"] == "business_day_full"


async def test_the_customer_changes_the_note_and_says_they_are_late(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    created = await book(other_client, setup, at(day, 9))
    token = created["manage_token"]
    noted = await other_client.post(
        f"/api/public/bookings/{token}/note", json={"note": "Llevo a mi hija"}
    )
    assert noted.json()["note"] == "Llevo a mi hija"
    too_soon = await other_client.post(f"/api/public/bookings/{token}/late", json={"minutes": 10})
    assert too_soon.json()["detail"] == "not_now"
    params = {"from": at(day, 0), "to": at(day, 23)}
    [booking] = (await client.get("/api/bookings", params=params)).json()
    soon = (datetime.now(UTC) + timedelta(minutes=30)).replace(microsecond=0).isoformat()
    await client.post(f"/api/bookings/{booking['id']}/move", json={"starts_at": soon})
    late = await other_client.post(f"/api/public/bookings/{token}/late", json={"minutes": 15})
    assert late.status_code == 200, late.text
    assert late.json()["late_minutes"] == 15


async def test_review_delay_budget_contacts_and_reviews_csv(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        "/api/business", json={"review_delay_hours": 3, "expense_budget_minor": 5_000_000}
    )
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    params = {"from": at(day, 0), "to": at(day, 23)}
    [booking] = (await client.get("/api/bookings", params=params)).json()
    before = datetime.now(UTC)
    await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "completed"})
    asks = [
        m for m in (await client.get("/api/notifications")).json() if m["kind"] == "review_request"
    ]
    sent = datetime.fromisoformat(asks[0]["send_at"])
    assert sent >= before + timedelta(hours=3) - timedelta(minutes=1)
    await client.post(
        "/api/expenses",
        json={"day": str(day), "category": "Insumos", "amount_minor": 1_000_000, "method": "cash"},
    )
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["expense_budget"]["budget_minor"] == 5_000_000
    assert report["expense_budget"]["expenses_minor"] == 1_000_000
    cards = await client.get("/api/customers/export.vcf")
    assert cards.status_code == 200
    assert "BEGIN:VCARD" in cards.text and "FN:Ana Gómez" in cards.text
    reviews = await client.get("/api/reviews/export.csv")
    assert reviews.text.lstrip("\ufeff").startswith("fecha,cliente,servicio")
