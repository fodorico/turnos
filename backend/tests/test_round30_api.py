from datetime import datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": customer(),
        **fields,
    }


async def test_days_between_and_start_times(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service_url = f"/api/services/{setup['service']['id']}"
    saved = await client.patch(
        service_url, json={"min_days_between": 7, "starts_from": "10:00", "starts_until": "11:00"}
    )
    assert saved.json()["starts_from"] == "10:00:00"
    day = a_week_ahead()
    slots = (
        await other_client.get(
            f"/api/public/businesses/{setup['slug']}/availability",
            params={"service_id": setup["service"]["id"], "day": str(day)},
        )
    ).json()["slots"]
    hours = sorted({datetime.fromisoformat(s["starts_at"]).astimezone(TZ).hour for s in slots})
    assert hours == [10, 11], hours
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    early = await other_client.post(url, json=body(setup, at(day, 9)))
    assert early.status_code == 422
    first = await other_client.post(url, json=body(setup, at(day, 10)))
    assert first.status_code == 201, first.text
    next_day = await other_client.post(url, json=body(setup, at(day + timedelta(days=1), 10)))
    assert next_day.json()["detail"] == "too_soon"
    later = await other_client.post(url, json=body(setup, at(day + timedelta(days=7), 10)))
    assert later.status_code == 201, later.text


async def test_follow_up_message_after_the_visit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        f"/api/services/{setup['service']['id']}",
        json={"followup_days": 3, "followup_message": "¿Cómo seguís? Hidratá la zona."},
    )
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    done = await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
    assert done.status_code == 200, done.text
    outbox = (await client.get("/api/notifications")).json()
    follow = [n for n in outbox if n["kind"] == "followup"]
    assert len(follow) == 1 and "Hidratá la zona" in follow[0]["body"]
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "no_show"})
    outbox = (await client.get("/api/notifications")).json()
    assert [n["status"] for n in outbox if n["kind"] == "followup"] == ["cancelled"]


async def test_door_by_code_qr_product_margin_and_search_by_document(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"door_check_in": True})
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    qr = await other_client.get(f"/api/public/bookings/{made['manage_token']}/qr.svg")
    assert qr.status_code == 200 and qr.text.startswith("<svg")
    door = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/check-in", json={"code": made["code"]}
    )
    assert door.json()["detail"] == "no_booking_now"
    product = await client.post(
        "/api/products", json={"name": "Shampoo", "price_minor": 500_000, "cost_minor": 200_000}
    )
    assert product.json()["cost_minor"] == 200_000
    customers = (await client.get("/api/customers")).json()
    await client.patch(f"/api/customers/{customers[0]['id']}", json={"document": "33444555"})
    found = (await client.get("/api/customers", params={"search": "33444"})).json()
    assert [c["id"] for c in found] == [customers[0]["id"]]
    csv = await client.get("/api/customers/export.csv")
    assert "dni" in csv.text.splitlines()[0] and "33444555" in csv.text


async def test_report_insurances_and_cancelled_by_service(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"ask_insurance": True})
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    made = await other_client.post(
        url, json=body(setup, at(day, 9), insurance="Swiss Medical 1234")
    )
    other = await book(other_client, setup, at(day, 10))
    found = (await client.get("/api/bookings/search", params={"q": made.json()["code"]})).json()
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
    await other_client.post(f"/api/public/bookings/{other['manage_token']}/cancel", json={})
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["insurances"] == [{"reason": "SWISS MEDICAL", "count": 1}]
    assert report["services"][0]["cancelled"] == 1
