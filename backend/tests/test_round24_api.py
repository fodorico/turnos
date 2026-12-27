from datetime import UTC, datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def agenda(client: AsyncClient, day: Any) -> list[dict[str, Any]]:
    listed = await client.get(
        "/api/bookings", params={"from": at(day, 0), "to": at(day + timedelta(days=1), 0)}
    )
    return list(listed.json())


async def test_the_screen_at_the_door_marks_who_arrived(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    [booking] = await agenda(client, day)
    soon = (datetime.now(UTC) + timedelta(minutes=10)).replace(microsecond=0).isoformat()
    await client.post(f"/api/bookings/{booking['id']}/move", json={"starts_at": soon})
    url = f"/api/public/businesses/{setup['slug']}/check-in"
    off = await other_client.post(url, json={"phone": customer()["phone"]})
    assert off.status_code == 404
    await client.patch("/api/business", json={"door_check_in": True})
    nobody = await other_client.post(url, json={"phone": "+54 9 11 4444-0000"})
    assert nobody.json()["detail"] == "no_booking_now"
    came = await other_client.post(url, json={"phone": customer()["phone"]})
    assert came.status_code == 200, came.text
    assert came.json()["first_name"] == "Ana"
    today = datetime.now(UTC).date()
    listed = await client.get(
        "/api/bookings",
        params={"from": at(today - timedelta(days=1), 0), "to": at(today + timedelta(days=2), 0)},
    )
    assert listed.json()[0]["arrived_at"] is not None


async def test_per_service_approval_and_first_visit_deposit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    service_url = f"/api/services/{setup['service']['id']}"
    saved = await client.patch(service_url, json={"deposit_first_visit_only": True})
    assert saved.json()["deposit_first_visit_only"] is True
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    assert first["deposit_minor"] > 0
    [booking] = await agenda(client, day)
    confirmed = await client.post(
        f"/api/bookings/{booking['id']}/status", json={"status": "confirmed", "deposit_paid": True}
    )
    assert confirmed.status_code == 200, confirmed.text
    done = await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "completed"})
    assert done.status_code == 200, done.text
    again = await book(other_client, setup, at(day, 11))
    assert again["deposit_minor"] == 0
    assert again["status"] == "confirmed"
    await client.patch(service_url, json={"requires_approval": True})
    asked = await book(other_client, setup, at(day, 12))
    assert asked["status"] == "pending_approval"


async def test_refund_window_welcome_words_and_note_templates(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    saved = await client.patch(
        "/api/business",
        json={
            "refund_until_hours": 24 * 30,
            "welcome_message": "¡Bienvenida!",
            "note_templates": ["Pagó con transferencia", "Viene con acompañante"],
        },
    )
    assert saved.json()["note_templates"] == ["Pagó con transferencia", "Viene con acompañante"]
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 11))
    booked = [m for m in (await client.get("/api/notifications")).json() if m["kind"] == "booked"]
    assert sum("¡Bienvenida!" in m["body"] for m in booked) == 1
    # Paid deposit, inside the window: cancelling keeps it.
    [one, _] = await agenda(client, day)
    await client.post(
        f"/api/bookings/{one['id']}/status", json={"status": "confirmed", "deposit_paid": True}
    )
    view = (await other_client.get(f"/api/public/bookings/{first['manage_token']}")).json()
    assert view["refund_if_cancelled"] is False
    cancelled = await other_client.post(f"/api/public/bookings/{first['manage_token']}/cancel")
    assert cancelled.json()["refund_due"] is False


async def test_unpaid_late_cancellations_and_who_misses_most(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 11))
    [one, two] = await agenda(client, day)
    await client.post(f"/api/bookings/{one['id']}/status", json={"status": "completed"})
    await client.post(f"/api/bookings/{two['id']}/status", json={"status": "no_show"})
    owed = (await client.get("/api/bookings/unpaid")).json()
    assert [(o["booking_id"], o["due_minor"]) for o in owed] == [(one["id"], one["price_minor"])]
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["top_no_shows"][0]["no_shows"] == 1
    assert report["late_cancellations"] == 0
