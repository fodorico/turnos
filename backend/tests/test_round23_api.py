from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def booking_body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {"service_id": setup["service"]["id"], "starts_at": starts_at, **fields}


async def test_video_link_at_home_and_returning_only(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service_url = f"/api/services/{setup['service']['id']}"
    saved = await client.patch(
        service_url, json={"meeting_url": "https://meet.example.com/abc", "at_home": True}
    )
    assert saved.json()["meeting_url"] == "https://meet.example.com/abc"
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["online_meeting"] is True
    assert page["services"][0]["at_home"] is True
    assert "meeting_url" not in page["services"][0]
    bookings_url = f"/api/public/businesses/{setup['slug']}/bookings"
    day = a_week_ahead()
    missing = await other_client.post(
        bookings_url, json=booking_body(setup, at(day, 10), customer=customer())
    )
    assert missing.json()["detail"] == "address_required"
    made = await other_client.post(
        bookings_url,
        json=booking_body(setup, at(day, 10), customer=customer(), address="Av. Corrientes 1234"),
    )
    assert made.status_code == 201, made.text
    assert made.json()["meeting_url"] == "https://meet.example.com/abc"
    assert made.json()["customer_address"] == "Av. Corrientes 1234"
    booked = next(
        m for m in (await client.get("/api/notifications")).json() if m["kind"] == "booked"
    )
    assert "https://meet.example.com/abc" in booked["body"]
    agenda = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert agenda[0]["customer_address"] == "Av. Corrientes 1234"

    await client.patch(service_url, json={"at_home": False, "returning_only": True})
    stranger = await other_client.post(
        bookings_url,
        json=booking_body(setup, at(day, 12), customer=customer(phone="+5491100000088")),
    )
    assert stranger.json()["detail"] == "returning_only"


async def test_email_birthday_heard_from_moves_tax_id_and_cancel_words(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    rules = await client.patch(
        "/api/business",
        json={
            "require_email": True,
            "ask_birthday": True,
            "ask_heard_from": True,
            "max_moves": 1,
            "tax_id": "20-12345678-9",
            "cover_url": "https://example.com/cover.jpg",
            "cancelled_message": "Te esperamos otro día.",
        },
    )
    assert rules.status_code == 200, rules.text
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["require_email"] and page["ask_birthday"] and page["ask_heard_from"]
    assert page["cover_url"] == "https://example.com/cover.jpg"
    bookings_url = f"/api/public/businesses/{setup['slug']}/bookings"
    day = a_week_ahead()
    no_email = await other_client.post(
        bookings_url, json=booking_body(setup, at(day, 10), customer=customer())
    )
    assert no_email.json()["detail"] == "email_required"
    made = await other_client.post(
        bookings_url,
        json=booking_body(
            setup,
            at(day, 10),
            customer=customer(email="ana@example.com", birth_month=5, birth_day=20),
            heard_from="instagram",
        ),
    )
    assert made.status_code == 201, made.text
    token = made.json()["manage_token"]
    assert made.json()["moves_left"] == 1
    agenda = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert (agenda[0]["customer"]["birth_month"], agenda[0]["customer"]["birth_day"]) == (5, 20)
    assert agenda[0]["heard_from"] == "instagram"
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["heard_from"] == [{"reason": "instagram", "count": 1}]
    moved = await other_client.post(
        f"/api/public/bookings/{token}/move", json={"starts_at": at(day, 11)}
    )
    assert moved.status_code == 200, moved.text
    assert moved.json()["moves_left"] == 0
    again = await other_client.post(
        f"/api/public/bookings/{token}/move", json={"starts_at": at(day, 12)}
    )
    assert again.json()["detail"] == "too_many_moves"
    receipt = (await other_client.get(f"/api/public/bookings/{token}/receipt")).json()
    assert receipt["business_tax_id"] == "20-12345678-9"
    await other_client.post(f"/api/public/bookings/{token}/cancel")
    cancelled = next(
        m for m in (await client.get("/api/notifications")).json() if m["kind"] == "cancelled"
    )
    assert "Te esperamos otro día." in cancelled["body"]


async def test_a_cover_has_to_be_https(client: AsyncClient) -> None:
    await set_up_business(client)
    bad = await client.patch("/api/business", json={"cover_url": "http://example.com/a.jpg"})
    assert bad.status_code == 422
    assert book is not None
