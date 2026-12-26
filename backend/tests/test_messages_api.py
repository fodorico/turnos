from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business, sign_up


async def _outbox(client: AsyncClient) -> list[dict[str, str]]:
    return list((await client.get("/api/notifications")).json())


async def test_a_confirmed_booking_sends_its_message_and_schedules_a_reminder(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    created = await book(other_client, setup, at(a_week_ahead(), 9))
    outbox = await _outbox(client)
    kinds = {item["kind"]: item for item in outbox}
    assert set(kinds) == {"booked", "reminder"}
    assert kinds["booked"]["status"] == "sent"
    assert created["manage_token"] in kinds["booked"]["body"]
    assert kinds["reminder"]["status"] == "scheduled"
    assert kinds["booked"]["to"] == "+5491155550000"


async def test_a_paid_deposit_confirms_with_a_message(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    created = await book(other_client, setup, at(a_week_ahead(), 9))
    # The reminder of the booking and, before the hold ends, one of the unpaid deposit.
    assert sorted(item["kind"] for item in await _outbox(client)) == [
        "deposit_reminder",
        "reminder",
    ]
    reference = created["checkout_url"].split("/pagar/")[1].split("?")[0]
    await other_client.post(f"/api/payments/mock/{reference}", json={"approved": True})
    kinds = sorted(item["kind"] for item in await _outbox(client))
    assert kinds == ["confirmed", "deposit_reminder", "reminder"]


async def test_moving_replaces_the_reminder_and_cancelling_drops_it(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    created = await book(other_client, setup, at(day, 9))
    token = created["manage_token"]
    moved = await other_client.post(
        f"/api/public/bookings/{token}/move", json={"starts_at": at(day, 11)}
    )
    assert moved.status_code == 200, moved.text
    reminders = [item for item in await _outbox(client) if item["kind"] == "reminder"]
    assert sorted(item["status"] for item in reminders) == ["cancelled", "scheduled"]
    assert any(item["kind"] == "moved" for item in await _outbox(client))
    await other_client.post(f"/api/public/bookings/{token}/cancel")
    outbox = await _outbox(client)
    assert [item["status"] for item in outbox if item["kind"] == "reminder"] == [
        "cancelled",
        "cancelled",
    ]
    assert "cancelaste" in next(i for i in outbox if i["kind"] == "cancelled")["body"]


async def test_no_reminder_when_the_business_turns_them_off(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"reminder_hours": 0})
    await book(other_client, setup, at(a_week_ahead(), 9))
    assert [item["kind"] for item in await _outbox(client)] == ["booked"]


async def test_the_customer_confirms_they_are_coming(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    created = await book(other_client, setup, at(day, 9))
    response = await other_client.post(f"/api/public/bookings/{created['manage_token']}/attend")
    assert response.status_code == 200, response.text
    assert response.json()["attendance_confirmed_at"] is not None
    [item] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert item["attendance_confirmed_at"] is not None


async def test_the_waitlist_hears_when_a_time_frees_up(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    joined = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/waitlist",
        json={
            "service_id": setup["service"]["id"],
            "day": day.isoformat(),
            "customer": customer(full_name="Bruno", phone="1155550002"),
        },
    )
    assert joined.status_code == 201, joined.text
    [entry] = (await client.get("/api/waitlist")).json()
    assert entry["customer_name"] == "Bruno"
    assert entry["notified_at"] is None

    bookings = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(f"/api/bookings/{bookings[0]['id']}/status", json={"status": "cancelled"})
    offers = [item for item in await _outbox(client) if item["kind"] == "waitlist"]
    assert [item["customer_name"] for item in offers] == ["Bruno"]
    assert setup["slug"] in offers[0]["body"]
    [entry] = (await client.get("/api/waitlist")).json()
    assert entry["notified_at"] is not None

    # Told once; a second freed time doesn't message them again.
    other = await book(other_client, setup, at(day, 10))
    await other_client.post(f"/api/public/bookings/{other['manage_token']}/cancel")
    assert len([i for i in await _outbox(client) if i["kind"] == "waitlist"]) == 1
    await client.delete(f"/api/waitlist/{entry['id']}")
    assert (await client.get("/api/waitlist")).json() == []


async def test_rejecting_a_request_tells_the_customer(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    await client.patch("/api/business", json={"requires_approval": True})
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    [item] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(f"/api/bookings/{item['id']}/status", json={"status": "confirmed"})
    kinds = [entry["kind"] for entry in await _outbox(client)]
    assert "requested" in kinds
    assert "deposit_requested" in kinds
    deposit = next(e for e in await _outbox(client) if e["kind"] == "deposit_requested")
    assert "/pagar/" in deposit["body"]


async def test_another_business_doesnt_see_the_outbox(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await book(other_client, setup, at(a_week_ahead(), 9))
    await sign_up(other_client, email="other@example.com")
    assert (await other_client.get("/api/notifications")).json() == []
