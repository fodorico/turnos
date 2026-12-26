from httpx import AsyncClient

from tests.conftest import PASSWORD
from tests.helpers import a_week_ahead, at, customer, set_up_business, sign_up


async def test_signup_opens_a_business_with_a_slug_from_its_name(client: AsyncClient) -> None:
    user = await sign_up(client)
    assert user["role"] == "owner"
    business = (await client.get("/api/business")).json()
    assert business["slug"] == "peluqueria-dona-rosa"
    assert business["timezone"] == "America/Argentina/Buenos_Aires"
    assert business["currency"] == "ARS"


async def test_two_businesses_with_one_name_get_different_slugs(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    await sign_up(client)
    await sign_up(other_client, email="other@example.com")
    first = (await client.get("/api/business")).json()["slug"]
    second = (await other_client.get("/api/business")).json()["slug"]
    assert first != second


async def test_one_email_one_account(client: AsyncClient, other_client: AsyncClient) -> None:
    await sign_up(client)
    response = await other_client.post(
        "/api/auth/signup",
        json={
            "business_name": "Otra",
            "full_name": "X",
            "email": "OWNER@example.com",
            "password": PASSWORD,
        },
    )
    assert response.status_code == 409
    assert response.json()["detail"] == "email_taken"


async def test_token_login_for_native_clients(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    await sign_up(client)
    response = await other_client.post(
        "/api/auth/token", json={"email": "owner@example.com", "password": PASSWORD}
    )
    assert response.status_code == 200
    token = response.json()["access_token"]
    me = await other_client.get("/api/auth/me", headers={"Authorization": f"Bearer {token}"})
    assert me.json()["email"] == "owner@example.com"


async def test_a_business_never_sees_another_ones_things(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    await sign_up(other_client, email="other@example.com")
    assert (await other_client.get("/api/resources")).json() == []
    assert (await other_client.get("/api/services")).json() == []
    response = await other_client.patch(
        f"/api/resources/{setup['resource_id']}", json={"name": "Mío"}
    )
    assert response.status_code == 404
    # Nor can it give its service another business's resource.
    response = await other_client.post(
        "/api/services",
        json={
            "name": "X",
            "duration_minutes": 30,
            "price_minor": 0,
            "resource_ids": [setup["resource_id"]],
        },
    )
    assert response.status_code == 422


async def test_deposit_from_a_percentage_or_a_fixed_amount(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    assert setup["service"]["deposit_minor"] == 300_000
    service_id = setup["service"]["id"]
    response = await client.patch(
        f"/api/services/{service_id}",
        json={"deposit_kind": "fixed", "deposit_value": 5_000_000},
    )
    # Never more than the price.
    assert response.json()["deposit_minor"] == 1_000_000


async def test_overlapping_hours_in_one_day_are_refused(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    hours = [
        {"weekday": 0, "starts": "09:00", "ends": "13:00"},
        {"weekday": 0, "starts": "12:00", "ends": "15:00"},
    ]
    response = await client.put(
        f"/api/resources/{setup['resource_id']}/hours", json={"hours": hours}
    )
    assert response.status_code == 422


async def test_panel_books_confirmed_and_refuses_a_clash(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    body = {
        "service_id": setup["service"]["id"],
        "resource_id": setup["resource_id"],
        # Outside working hours is fine from the panel.
        "starts_at": at(day, 18),
        "customer": customer(),
    }
    response = await client.post("/api/bookings", json=body)
    assert response.status_code == 201, response.text
    booking = response.json()
    assert booking["status"] == "confirmed"
    assert booking["source"] == "panel"
    assert booking["deposit_minor"] == 0
    clash = await client.post("/api/bookings", json={**body, "starts_at": at(day, 18, 30)})
    assert clash.status_code == 409
    assert clash.json()["detail"] == "slot_taken"
    listed = await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23, 59)})
    assert [item["id"] for item in listed.json()] == [booking["id"]]


async def test_status_changes_follow_the_allowed_steps(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    body = {
        "service_id": setup["service"]["id"],
        "resource_id": setup["resource_id"],
        "starts_at": at(a_week_ahead(), 10),
        "customer": customer(),
    }
    booking = (await client.post("/api/bookings", json=body)).json()
    done = await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "completed"})
    assert done.json()["status"] == "completed"
    back = await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "confirmed"})
    assert back.status_code == 409
    assert back.json()["detail"] == "invalid_transition"


async def test_staff_only_area_needs_a_session(other_client: AsyncClient) -> None:
    assert (await other_client.get("/api/business")).status_code == 401


async def test_a_post_can_stand_for_a_patch(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    response = await client.post(
        f"/api/resources/{setup['resource_id']}",
        json={"name": "Rosa P."},
        headers={"X-HTTP-Method-Override": "PATCH"},
    )
    assert response.status_code == 200, response.text
    assert response.json()["name"] == "Rosa P."
