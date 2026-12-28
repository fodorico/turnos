from datetime import date, timedelta

from httpx import AsyncClient

from tests.conftest import PASSWORD
from tests.helpers import a_week_ahead, at, book, set_up_business, sign_up


async def _day_bookings(client: AsyncClient, day: date) -> list[dict[str, object]]:
    return list(
        (await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})).json()
    )


async def test_a_customer_reviews_a_booking_they_came_to_once(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    created = await book(other_client, setup, at(day, 9))
    token = created["manage_token"]
    early = await other_client.post(f"/api/public/bookings/{token}/review", json={"rating": 5})
    assert early.status_code == 409
    assert early.json()["detail"] == "not_completed"
    [item] = await _day_bookings(client, day)
    await client.post(f"/api/bookings/{item['id']}/status", json={"status": "completed"})
    outbox = (await client.get("/api/notifications")).json()
    assert any(message["kind"] == "review_request" for message in outbox)

    review = await other_client.post(
        f"/api/public/bookings/{token}/review", json={"rating": 4, "comment": "Muy bien"}
    )
    assert review.status_code == 201, review.text
    assert review.json()["review_rating"] == 4
    again = await other_client.post(f"/api/public/bookings/{token}/review", json={"rating": 1})
    assert again.json()["detail"] == "already_reviewed"

    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["rating_average"] == 4.0
    assert page["rating_count"] == 1
    assert page["reviews"][0] == {
        "first_name": "Ana",
        "rating": 4,
        "comment": "Muy bien",
        "created_at": page["reviews"][0]["created_at"],
        "reply": "",
        "replied_at": None,
        "pinned": False,
        "praise": [],
    }
    [listed] = (await client.get("/api/reviews")).json()
    answered = await client.patch(
        f"/api/reviews/{listed['id']}", json={"reply": "  ¡Gracias, Ana! Te esperamos.  "}
    )
    assert answered.status_code == 200, answered.text
    assert answered.json()[0]["reply"] == "¡Gracias, Ana! Te esperamos."
    assert answered.json()[0]["replied_at"] is not None
    assert answered.json()[0]["hidden"] is False
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["reviews"][0]["reply"] == "¡Gracias, Ana! Te esperamos."
    taken_down = (await client.patch(f"/api/reviews/{listed['id']}", json={"reply": ""})).json()
    assert taken_down[0]["reply"] == ""
    assert taken_down[0]["replied_at"] is None
    too_long = await client.patch(f"/api/reviews/{listed['id']}", json={"reply": "x" * 501})
    assert too_long.status_code == 422
    await client.patch(f"/api/reviews/{listed['id']}", json={"hidden": True})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["rating_count"] == 0
    assert page["reviews"] == []


async def test_the_report_counts_revenue_no_shows_and_occupancy(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 10))
    await book(other_client, setup, at(day, 11))
    first, second, third = await _day_bookings(client, day)
    await client.post(f"/api/bookings/{first['id']}/status", json={"status": "completed"})
    await client.post(f"/api/bookings/{second['id']}/status", json={"status": "no_show"})
    await client.post(f"/api/bookings/{third['id']}/status", json={"status": "cancelled"})
    report = (
        await client.get("/api/reports", params={"from": day.isoformat(), "to": day.isoformat()})
    ).json()
    assert report["bookings"] == 3
    assert report["completed"] == 1
    assert report["no_shows"] == 1
    assert report["cancelled"] == 1
    assert report["revenue_minor"] == 1_000_000
    assert report["no_show_rate"] == 0.5
    # Open 9 to 13 (240 minutes); the completed and the no-show took 120.
    [resource] = report["resources"]
    assert resource["working_minutes"] == 240
    assert resource["booked_minutes"] == 120
    assert report["occupancy"] == 0.5
    assert report["new_customers"] == 1
    assert report["services"][0]["name"] == "Corte"


async def test_a_closure_takes_working_time_out_of_occupancy(client: AsyncClient) -> None:
    await set_up_business(client)
    day = a_week_ahead()
    await client.post(
        "/api/business/closures", json={"starts_at": at(day, 0), "ends_at": at(day, 11)}
    )
    report = (
        await client.get("/api/reports", params={"from": day.isoformat(), "to": day.isoformat()})
    ).json()
    assert report["resources"][0]["working_minutes"] == 120


async def test_a_bad_range_is_refused(client: AsyncClient) -> None:
    await set_up_business(client)
    day = a_week_ahead()
    response = await client.get(
        "/api/reports",
        params={"from": day.isoformat(), "to": (day - timedelta(days=1)).isoformat()},
    )
    assert response.status_code == 422


async def test_staff_work_the_agenda_but_cant_change_the_business(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    await set_up_business(client)
    added = await client.post(
        "/api/staff",
        json={"email": "julian@example.com", "full_name": "Julián", "password": PASSWORD},
    )
    assert added.status_code == 201, added.text
    assert added.json()["role"] == "staff"
    assert (
        await client.post(
            "/api/staff",
            json={"email": "julian@example.com", "full_name": "Otro", "password": PASSWORD},
        )
    ).status_code == 409
    login = await other_client.post(
        "/api/auth/login", json={"email": "julian@example.com", "password": PASSWORD}
    )
    assert login.status_code == 200, login.text
    assert (
        await other_client.get(
            "/api/bookings", params={"from": at(a_week_ahead(), 0), "to": at(a_week_ahead(), 23)}
        )
    ).status_code == 200
    assert (await other_client.patch("/api/business", json={"name": "X"})).status_code == 403
    assert (
        await other_client.get("/api/reports", params={"from": "2027-01-01", "to": "2027-01-02"})
    ).status_code == 403
    assert (
        await other_client.post(
            "/api/staff", json={"email": "x@example.com", "full_name": "X", "password": PASSWORD}
        )
    ).status_code == 403
    team = (await client.get("/api/staff")).json()
    assert [member["role"] for member in team] == ["owner", "staff"]
    owner_id = team[0]["id"]
    assert (
        await client.patch(f"/api/staff/{owner_id}", json={"is_active": False})
    ).status_code == 409
    await client.patch(f"/api/staff/{added.json()['id']}", json={"is_active": False})
    assert (await other_client.get("/api/business")).status_code == 401


async def test_the_calendar_feed_lists_the_agenda(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await book(other_client, setup, at(a_week_ahead(), 9))
    url = (await client.get("/api/business/calendar")).json()["url"]
    path = url[url.index("/api/calendar/") :]
    feed = await other_client.get(path)
    assert feed.status_code == 200
    assert feed.headers["content-type"].startswith("text/calendar")
    assert "BEGIN:VEVENT" in feed.text
    assert "SUMMARY:Corte: Ana Gómez" in feed.text
    assert "\r\n" in feed.text
    rotated = (await client.post("/api/business/calendar/rotate")).json()["url"]
    assert rotated != url
    assert (await other_client.get(path)).status_code == 404


async def test_another_business_cant_touch_reviews_or_staff(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    await set_up_business(client)
    added = (
        await client.post(
            "/api/staff",
            json={"email": "julian@example.com", "full_name": "Julián", "password": PASSWORD},
        )
    ).json()
    await sign_up(other_client, email="other@example.com")
    assert (
        await other_client.patch(f"/api/staff/{added['id']}", json={"is_active": False})
    ).status_code == 404
    assert (await other_client.get("/api/reviews")).json() == []
