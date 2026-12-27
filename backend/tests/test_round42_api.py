from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_own_step_packages_on_page_and_waitlist_part_of_day(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service_id = setup["service"]["id"]
    saved = await client.patch(f"/api/services/{service_id}", json={"slot_step_minutes": 60})
    assert saved.json()["slot_step_minutes"] == 60
    day = a_week_ahead()
    slots = (
        await other_client.get(
            f"/api/public/businesses/{setup['slug']}/availability",
            params={"service_id": service_id, "day": str(day)},
        )
    ).json()["slots"]
    # Open 9 to 13 with a 60-minute service: every hour, not every 15 minutes.
    assert len(slots) == 4 and all(s["starts_at"][14:16] == "00" for s in slots)
    await client.post(
        "/api/packages", json={"name": "Pack 4", "sessions": 4, "price_minor": 3_000_000}
    )
    await client.patch("/api/business", json={"show_packages": True})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["packages"][0]["name"] == "Pack 4" and page["packages"][0]["sessions"] == 4
    joined = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/waitlist",
        json={
            "service_id": service_id,
            "day": str(day + timedelta(days=1)),
            "customer": customer(),
            "part_of_day": "afternoon",
        },
    )
    assert joined.status_code in (200, 201), joined.text
    [entry] = (await client.get("/api/waitlist")).json()
    assert entry["part_of_day"] == "afternoon"


async def test_product_code_and_cancelled_per_professional(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    product = await client.post(
        "/api/products", json={"name": "Shampoo", "code": "779123", "price_minor": 100_000}
    )
    assert product.json()["code"] == "779123"
    changed = await client.patch(f"/api/products/{product.json()['id']}", json={"code": "A-1"})
    assert changed.json()["code"] == "A-1"
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "cancelled"})
    year = a_week_ahead().year
    report = (
        await client.get("/api/reports", params={"from": f"{year}-01-01", "to": f"{year}-12-31"})
    ).json()
    assert report["resources"][0]["cancelled"] == 1
