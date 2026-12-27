from datetime import UTC, datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": customer(),
        **fields,
    }


async def test_last_minute_discount_only_close_to_the_time(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    saved = await client.patch(
        "/api/business", json={"last_minute_hours": 3, "last_minute_percent": 20}
    )
    assert saved.json()["last_minute_hours"] == 3
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["last_minute_hours"] == 3 and page["last_minute_percent"] == 20
    url = f"/api/public/businesses/{setup['slug']}/quote"
    soon = (datetime.now(UTC) + timedelta(hours=1)).isoformat()
    close = (
        await other_client.post(url, json={"service_id": setup["service"]["id"], "starts_at": soon})
    ).json()
    assert close["last_minute"] is True
    assert close["price_minor"] == 800_000 and close["adjustment_minor"] == -200_000
    later = (
        await other_client.post(
            url, json={"service_id": setup["service"]["id"], "starts_at": at(a_week_ahead(), 9)}
        )
    ).json()
    assert later["last_minute"] is False and later["price_minor"] == 1_000_000


async def test_document_monthly_limit_and_seats(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"ask_document": True, "monthly_limit": 1})
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    day = a_week_ahead()
    missing = await other_client.post(url, json=body(setup, at(day, 9)))
    assert missing.json()["detail"] == "document_required"
    made = await other_client.post(url, json=body(setup, at(day, 9), document="30.123.456"))
    assert made.status_code == 201, made.text
    assert len(made.json()["code"]) == 6
    second = await other_client.post(url, json=body(setup, at(day, 11), document="30.123.456"))
    if day.month == (day + timedelta(hours=2)).month:
        assert second.json()["detail"] == "month_limit"
    customers = (await client.get("/api/customers")).json()
    assert customers[0]["document"] == "30.123.456"
    await client.patch("/api/business", json={"ask_document": False, "monthly_limit": 0})
    service_url = f"/api/services/{setup['service']['id']}"
    saved = await client.patch(
        service_url, json={"capacity": 5, "max_seats": 2, "photo_url": "https://x.example/a.jpg"}
    )
    assert saved.json()["max_seats"] == 2
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["photo_url"] == "https://x.example/a.jpg"
    many = await other_client.post(url, json=body(setup, at(day, 12), seats=3))
    assert many.json()["detail"] == "too_many_seats"
    bad = await client.patch(service_url, json={"photo_url": "http://x.example/a.jpg"})
    assert bad.status_code == 422


async def test_code_search_resend_messages_and_other_bookings(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    second = await book(other_client, setup, at(day, 11))
    found = (await client.get("/api/bookings/search", params={"q": first["code"].lower()})).json()
    assert [b["code"] for b in found] == [first["code"]]
    token = first["manage_token"]
    others = (await other_client.get(f"/api/public/bookings/{token}/others")).json()
    assert [o["code"] for o in others] == [second["code"]]
    booking_id = found[0]["id"]
    sent = await client.post(f"/api/bookings/{booking_id}/resend")
    assert sent.status_code == 200, sent.text
    assert first["code"] in sent.json()["body"]
    off = await other_client.post(f"/api/public/bookings/{token}/messages", json={"off": True})
    assert off.json()["messages_off"] is True
    customers = (await client.get("/api/customers")).json()
    assert customers[0]["no_messages"] is True
    outbox = (await client.get("/api/notifications")).json()
    later = [n for n in outbox if n["status"] not in ("sent",)]
    assert later and all(n["status"] in ("muted", "cancelled", "skipped") for n in later)
    on = await other_client.post(f"/api/public/bookings/{token}/messages", json={"off": False})
    assert on.json()["messages_off"] is False


async def test_report_counts_payments_by_method(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    made = await book(other_client, setup, at(day, 9))
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    paid = await client.post(
        f"/api/bookings/{found[0]['id']}/counter-payments",
        json={"method": "cash", "amount_minor": 500_000, "tip_minor": 50_000},
    )
    assert paid.status_code == 201, paid.text
    today = datetime.now(UTC).date()
    report = (
        await client.get(
            "/api/reports",
            params={"from": str(today - timedelta(days=1)), "to": str(today + timedelta(days=1))},
        )
    ).json()
    assert report["methods"] == [
        {"method": "cash", "amount_minor": 500_000, "tip_minor": 50_000, "count": 1}
    ]
