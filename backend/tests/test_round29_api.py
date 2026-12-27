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


async def test_gallery_no_slots_message_and_google_link(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    saved = await client.patch(
        "/api/business",
        json={
            "gallery": ["https://x.example/1.jpg", "", "https://x.example/1.jpg"],
            "no_slots_message": "Escribinos por WhatsApp",
            "google_review_url": "https://g.page/r/abc/review",
        },
    )
    assert saved.json()["gallery"] == ["https://x.example/1.jpg"]
    bad = await client.patch("/api/business", json={"gallery": ["http://x.example/1.jpg"]})
    assert bad.status_code == 422
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["gallery"] == ["https://x.example/1.jpg"]
    assert page["no_slots_message"] == "Escribinos por WhatsApp"
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    assert made["google_review_url"] == "https://g.page/r/abc/review"


async def test_coupon_minimum_and_weekdays(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    other_day = (day.weekday() + 1) % 7
    await client.post(
        "/api/coupons",
        json={"code": "MINIMO", "kind": "percent", "value": 10, "min_price_minor": 2_000_000},
    )
    await client.post(
        "/api/coupons",
        json={"code": "DIAS", "kind": "percent", "value": 10, "weekdays": [other_day]},
    )
    quote = f"/api/public/businesses/{setup['slug']}/quote"
    low = await other_client.post(
        quote, json={"service_id": setup["service"]["id"], "coupon_code": "minimo"}
    )
    assert low.json()["detail"] == "coupon_min_price"
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    wrong = await other_client.post(url, json=body(setup, at(day, 9), coupon_code="dias"))
    assert wrong.json()["detail"] == "coupon_weekday"
    undated = await other_client.post(
        quote, json={"service_id": setup["service"]["id"], "coupon_code": "dias"}
    )
    assert undated.status_code == 200
    listed = (await client.get("/api/coupons")).json()
    assert {c["code"]: c["weekdays"] for c in listed}["DIAS"] == [other_day]


async def test_pinned_review_shows_first_and_professional_feed(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    tokens = []
    for hour in (9, 10):
        made = await book(other_client, setup, at(day, hour))
        tokens.append(made["manage_token"])
    found = (await client.get("/api/bookings/search", params={"q": "Ana"})).json()
    for booking in found:
        await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "completed"})
    for token, stars in zip(tokens, (5, 4), strict=True):
        left = await other_client.post(
            f"/api/public/bookings/{token}/review", json={"rating": stars, "comment": f"{stars}"}
        )
        assert left.status_code in (200, 201), left.text
    reviews = (await client.get("/api/reviews")).json()
    four = next(r for r in reviews if r["rating"] == 4)
    pinned = await client.patch(f"/api/reviews/{four['id']}", json={"pinned": True})
    assert next(r for r in pinned.json() if r["id"] == four["id"])["pinned"] is True
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}/reviews")).json()
    assert page["reviews"][0]["rating"] == 4 and page["reviews"][0]["pinned"] is True
    feed_url = (await client.get("/api/business/calendar")).json()["url"]
    path = feed_url.split("://", 1)[1].split("/", 1)[1]
    every = await other_client.get(f"/{path}")
    assert every.text.count("BEGIN:VEVENT") == 2
    none = await other_client.get(f"/{path}", params={"profesional": setup["resource_id"] + 999})
    assert none.text.count("BEGIN:VEVENT") == 0
