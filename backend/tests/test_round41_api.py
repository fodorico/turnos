from datetime import timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def booking_body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": customer(),
        **fields,
    }


async def test_weekly_limit_address_and_coupon_start(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    resource = await client.patch(
        f"/api/resources/{setup['resource_id']}", json={"weekly_limit": 1}
    )
    assert resource.json()["weekly_limit"] == 1
    day = a_week_ahead()
    monday = day - timedelta(days=day.weekday())
    await book(other_client, setup, at(monday, 9))
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    full = await other_client.post(url, json=booking_body(setup, at(monday + timedelta(days=2), 9)))
    assert full.status_code == 422 and full.json()["detail"] == "slot_unavailable"
    await client.patch(f"/api/resources/{setup['resource_id']}", json={"weekly_limit": 0})
    await client.patch(f"/api/services/{setup['service']['id']}", json={"at_home": True})
    made = await other_client.post(
        url,
        json=booking_body(setup, at(monday + timedelta(days=3), 9), address="Av. Rivadavia 1"),
    )
    assert made.status_code == 201, made.text
    ana = (await client.get("/api/customers")).json()[0]
    assert ana["address"] == "Av. Rivadavia 1"
    edited = await client.patch(f"/api/customers/{ana['id']}", json={"address": "Mitre 20"})
    assert edited.json()["address"] == "Mitre 20"
    future = (day + timedelta(days=30)).isoformat()
    coupon = await client.post(
        "/api/coupons", json={"code": "LUEGO", "kind": "percent", "value": 10, "valid_from": future}
    )
    assert coupon.json()["valid_from"] == future
    early = await other_client.post(
        url,
        json=booking_body(
            setup,
            at(monday + timedelta(days=4), 9),
            address="Mitre 20",
            coupon_code="LUEGO",
        ),
    )
    assert early.status_code == 422 and early.json()["detail"] == "coupon_not_started"


async def test_search_by_document_sort_by_cancellations_and_service_ticket(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    ana = (await client.get("/api/customers")).json()[0]
    await client.patch(f"/api/customers/{ana['id']}", json={"document": "28777666"})
    found = (await client.get("/api/bookings/search", params={"q": "28777666"})).json()
    assert [b["code"] for b in found] == [made["code"]]
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
    sorted_ = await client.get("/api/customers", params={"sort": "cancellations"})
    assert sorted_.status_code == 200
    year = a_week_ahead().year
    report = (
        await client.get("/api/reports", params={"from": f"{year}-01-01", "to": f"{year}-12-31"})
    ).json()
    assert report["services"][0]["average_ticket_minor"] == 1_000_000
