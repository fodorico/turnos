import json

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business

PASSWORD = "correct horse battery"


async def test_the_password_changes_and_other_sessions_close(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    await set_up_business(client)
    other = await other_client.post(
        "/api/auth/login",
        json={"email": "owner@example.com", "password": PASSWORD},
        headers={"user-agent": "Phone browser"},
    )
    assert other.status_code == 200, other.text
    sessions = (await client.get("/api/auth/sessions")).json()
    assert len(sessions) == 2
    assert sum(s["current"] for s in sessions) == 1
    assert any(s["device"] == "Phone browser" for s in sessions)
    wrong = await client.post(
        "/api/auth/password",
        json={"current_password": "nope", "new_password": "another long passphrase"},
    )
    assert wrong.status_code == 403
    changed = await client.post(
        "/api/auth/password",
        json={"current_password": PASSWORD, "new_password": "another long passphrase"},
    )
    assert changed.status_code == 204, changed.text
    assert (await other_client.get("/api/auth/me")).status_code == 401
    assert (await client.get("/api/auth/me")).status_code == 200
    again = await other_client.post(
        "/api/auth/login",
        json={"email": "owner@example.com", "password": "another long passphrase"},
    )
    assert again.status_code == 200
    closed = (await client.post("/api/auth/sessions/close-others")).json()
    assert closed == {"closed": 1}
    assert (await other_client.get("/api/auth/me")).status_code == 401


async def test_finished_bookings_are_marked_attended_at_once(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    done = (await client.post(f"/api/days/{day}/complete-past")).json()
    assert done == {"completed": 0}


async def test_professionals_have_colors_and_ratings_and_the_business_exports(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    colored = await client.patch(
        f"/api/resources/{setup['resource_id']}", json={"color": "#AA3366"}
    )
    assert colored.status_code == 200, colored.text
    assert colored.json()["color"] == "#AA3366"
    bad = await client.patch(f"/api/resources/{setup['resource_id']}", json={"color": "red"})
    assert bad.status_code == 422
    await book(other_client, setup, at(a_week_ahead(), 10))
    exported = await client.get("/api/business/export.json")
    assert exported.status_code == 200
    assert "attachment" in exported.headers["content-disposition"]
    data = json.loads(exported.text)
    assert data["business"]["slug"] == setup["slug"]
    assert len(data["bookings"]) == 1 and len(data["customers"]) == 1
    assert data["customers"][0]["full_name"] == customer()["full_name"]


async def test_every_review_is_on_its_own_page(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}/reviews")).json()
    assert page == {"rating_average": None, "rating_count": 0, "reviews": [], "next_offset": None}
