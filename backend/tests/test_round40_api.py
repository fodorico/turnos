from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str) -> dict[str, Any]:
    return {"service_id": setup["service"]["id"], "starts_at": starts_at, "customer": customer()}


async def test_once_per_customer_and_coming_limit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service_id = setup["service"]["id"]
    await client.patch(f"/api/services/{service_id}", json={"once_per_customer": True})
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    await book(other_client, setup, at(day, 9))
    again = await other_client.post(url, json=body(setup, at(day, 11)))
    assert again.status_code == 409 and again.json()["detail"] == "service_once"
    await client.patch(
        f"/api/services/{service_id}", json={"once_per_customer": False, "max_upcoming": 2}
    )
    second = await other_client.post(url, json=body(setup, at(day, 11)))
    assert second.status_code == 201, second.text
    third = await other_client.post(url, json=body(setup, at(day, 12)))
    assert third.status_code == 409 and third.json()["detail"] == "service_upcoming"


async def test_page_count_tax_hidden_duration_and_searches(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service_id = setup["service"]["id"]
    await client.patch("/api/business", json={"show_count": True, "tax_percent": 21})
    await client.patch(f"/api/services/{service_id}", json={"hide_duration": True})
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    booking_id = found[0]["id"]
    await client.put(f"/api/bookings/{booking_id}/staff-note", json={"note": "Viene con muletas"})
    await client.post(f"/api/bookings/{booking_id}/status", json={"status": "completed"})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["attended_count"] == 1 and page["tax_percent"] == 21
    assert page["services"][0]["hide_duration"] is True
    by_note = (await client.get("/api/bookings/search", params={"q": "muletas"})).json()
    assert [b["id"] for b in by_note] == [booking_id]
    ana = (await client.get("/api/customers")).json()[0]
    await client.patch(f"/api/customers/{ana['id']}", json={"notes": "Prefiere la tarde"})
    listed = (await client.get("/api/customers", params={"search": "tarde"})).json()
    assert [c["id"] for c in listed] == [ana["id"]]
    sorted_ = await client.get("/api/customers", params={"sort": "no_shows"})
    assert sorted_.status_code == 200
