from datetime import datetime, timedelta

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, customer, set_up_business

STAFF = {"email": "julian@example.com", "full_name": "Julián", "password": "correct horse battery"}


async def test_the_owner_sees_who_did_what(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client)
    created = (
        await client.post(
            "/api/bookings",
            json={
                "service_id": setup["service"]["id"],
                "resource_id": setup["resource_id"],
                "starts_at": at(a_week_ahead(), 9),
                "customer": customer(),
            },
        )
    ).json()
    booking_id = created["id"]
    await client.post("/api/staff", json=STAFF)
    await other_client.post(
        "/api/auth/login", json={"email": STAFF["email"], "password": STAFF["password"]}
    )
    paid = await other_client.post(
        f"/api/bookings/{booking_id}/counter-payments",
        json={"method": "cash", "amount_minor": 500_000, "tip_minor": 50_000},
    )
    assert paid.status_code == 201
    await other_client.put(f"/api/bookings/{booking_id}/staff-note", json={"note": "Trae foto"})
    # Saving the same note again is not new activity.
    await other_client.put(f"/api/bookings/{booking_id}/staff-note", json={"note": "Trae foto"})
    moved_to = at(a_week_ahead(), 11)
    await other_client.post(f"/api/bookings/{booking_id}/move", json={"starts_at": moved_to})
    await client.post(f"/api/bookings/{booking_id}/status", json={"status": "completed"})
    today = datetime.now(TZ).date()
    entries = (
        await client.get(
            "/api/activity", params={"from": today.isoformat(), "to": today.isoformat()}
        )
    ).json()
    assert [(e["action"], e["user_name"]) for e in entries] == [
        ("status_changed", "Rosa Pérez"),
        ("booking_moved", "Julián"),
        ("staff_note", "Julián"),
        ("payment_taken", "Julián"),
        ("booking_created", "Rosa Pérez"),
    ]
    assert entries[0]["status"] == "completed"
    assert datetime.fromisoformat(entries[1]["moved_to"]) == datetime.fromisoformat(moved_to)
    assert entries[3]["amount_minor"] == 550_000
    assert {e["customer_name"] for e in entries} == {"Ana Gómez"}
    assert {e["service_name"] for e in entries} == {"Corte"}
    # Only the owner reads it.
    assert (
        await other_client.get(
            "/api/activity", params={"from": today.isoformat(), "to": today.isoformat()}
        )
    ).status_code == 403
    too_long = await client.get(
        "/api/activity",
        params={"from": today.isoformat(), "to": (today + timedelta(days=40)).isoformat()},
    )
    assert too_long.status_code == 422
