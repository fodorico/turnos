from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_weekly_limit_uses_per_customer_and_public_note(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"weekly_limit": 1})
    day = a_week_ahead()
    monday = day - timedelta(days=day.weekday())
    first = await book(other_client, setup, at(monday, 9))
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    body = {"service_id": setup["service"]["id"], "customer": customer()}
    second = await other_client.post(
        url, json={**body, "starts_at": at(monday + timedelta(days=2), 9)}
    )
    assert second.status_code == 409 and second.json()["detail"] == "business_week_limit"
    await client.patch("/api/business", json={"weekly_limit": 0})
    await client.post(
        "/api/coupons",
        json={"code": "DOSVECES", "kind": "percent", "value": 10, "max_uses_per_customer": 2},
    )
    for hour in (10, 11):
        used = await other_client.post(
            url,
            json={
                **body,
                "starts_at": at(monday + timedelta(days=3), hour),
                "coupon_code": "DOSVECES",
            },
        )
        assert used.status_code == 201, used.text
    third = await other_client.post(
        url,
        json={**body, "starts_at": at(monday + timedelta(days=3), 12), "coupon_code": "DOSVECES"},
    )
    assert third.status_code == 422 and third.json()["detail"] == "coupon_used"
    ana = (await client.get("/api/customers")).json()[0]
    saved = await client.patch(
        f"/api/customers/{ana['id']}", json={"public_note": "Traé tus estudios."}
    )
    assert saved.json()["public_note"] == "Traé tus estudios."
    mine = (await other_client.get(f"/api/public/bookings/{first['manage_token']}")).json()
    assert mine["customer_public_note"] == "Traé tus estudios."


async def test_auto_tag_who_booked_and_year_ago(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"auto_tag": "habitué", "auto_tag_visits": 1})
    day = a_week_ahead()
    made = await client.post(
        "/api/bookings",
        json={
            "service_id": setup["service"]["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(day, 10),
            "customer": customer(),
        },
    )
    booking = made.json()
    assert booking["created_by_name"] != ""
    await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "completed"})
    ana = (await client.get("/api/customers")).json()[0]
    assert "habitué" in ana["tags"]
    online = await book(other_client, setup, at(day, 12))
    found = (await client.get("/api/bookings/search", params={"q": online["code"]})).json()
    assert found[0]["created_by_name"] == ""
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["online_revenue_minor"] == 1_000_000
    assert report["panel_revenue_minor"] == 1_000_000
    assert report["year_ago"] is None
    assert report["resources"][0]["new_customers"] == 1
