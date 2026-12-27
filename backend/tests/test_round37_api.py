from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_coupon_batch_bulk_tag_and_year(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    made = await client.post(
        "/api/coupons/batch", json={"prefix": "rifa", "count": 5, "kind": "percent", "value": 50}
    )
    assert made.status_code == 201, made.text
    codes = [c["code"] for c in made.json()]
    assert len(set(codes)) == 5 and all(c.startswith("RIFA-") for c in codes)
    assert all(c["max_uses"] == 1 for c in made.json())
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    used = await other_client.post(
        url,
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 9),
            "customer": {"full_name": "Ana Gómez", "phone": "+54 9 11 5555-0000"},
            "coupon_code": codes[0],
        },
    )
    assert used.json()["price_minor"] == 500_000
    ana = (await client.get("/api/customers")).json()[0]
    tagged = await client.post(
        "/api/customers/tags/add", json={"customer_ids": [ana["id"]], "tag": "rifa"}
    )
    assert tagged.json()["customers"] == 1
    again = await client.post(
        "/api/customers/tags/add", json={"customer_ids": [ana["id"]], "tag": "rifa"}
    )
    assert again.json()["customers"] == 0
    found = (await client.get("/api/bookings/search", params={"q": used.json()["code"]})).json()
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
    year = (await client.get("/api/reports/year", params={"year": day.year})).json()
    month = year["months"][day.month - 1]
    assert month["bookings"] == 1 and month["completed"] == 1 and month["revenue_minor"] == 500_000
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["services"][0]["no_shows"] == 0


async def test_suggested_service_team_toggle_and_preferred_name(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    extra = (
        await client.post(
            "/api/services",
            json={
                "name": "Lavado",
                "duration_minutes": 30,
                "price_minor": 200_000,
                "deposit_kind": "none",
                "deposit_value": 0,
                "resource_ids": [setup["resource_id"]],
            },
        )
    ).json()
    await client.patch(
        f"/api/services/{setup['service']['id']}", json={"suggest_service_id": extra["id"]}
    )
    await client.patch("/api/business", json={"show_team": False})
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    assert made["suggested_service_id"] == extra["id"]
    assert made["suggested_service_name"] == "Lavado"
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["show_team"] is False
    ana = (await client.get("/api/customers")).json()[0]
    saved = await client.patch(f"/api/customers/{ana['id']}", json={"preferred_name": "Anita"})
    assert saved.json()["preferred_name"] == "Anita"
    cleared = await client.patch(
        f"/api/services/{setup['service']['id']}", json={"suggest_service_id": 0}
    )
    assert cleared.json()["suggest_service_id"] is None
