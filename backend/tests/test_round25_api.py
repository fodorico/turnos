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


async def test_who_it_s_for_and_the_note_the_service_asks(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    saved = await client.patch(
        f"/api/services/{setup['service']['id']}",
        json={"asks_attendee": True, "note_required": True, "note_hint": "¿Qué raza es?"},
    )
    assert saved.json()["note_hint"] == "¿Qué raza es?"
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["asks_attendee"] and page["services"][0]["note_required"]
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    day = a_week_ahead()
    no_note = await other_client.post(url, json=body(setup, at(day, 9)))
    assert no_note.json()["detail"] == "note_required"
    made = await other_client.post(
        url, json=body(setup, at(day, 9), note="Caniche", attendee_name="Toby")
    )
    assert made.status_code == 201, made.text
    assert made.json()["attendee_name"] == "Toby"
    listed = await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    assert listed.json()[0]["attendee_name"] == "Toby"


async def test_one_booking_a_day_and_the_business_s_lists(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    saved = await client.patch(
        "/api/business",
        json={
            "one_per_day": True,
            "frequent_visits": 5,
            "tip_percents": [10, 15],
            "cancel_reasons": ["Me enfermé", "Me surgió algo"],
        },
    )
    assert saved.json()["tip_percents"] == [10, 15]
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["cancel_reasons"] == ["Me enfermé", "Me surgió algo"]
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    second = await other_client.post(url, json=body(setup, at(day, 11)))
    assert second.json()["detail"] == "one_per_day"


async def test_coupons_once_per_customer_and_for_a_first_visit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    once = await client.post(
        "/api/coupons",
        json={"code": "UNAVEZ", "kind": "percent", "value": 10, "once_per_customer": True},
    )
    assert once.status_code == 201, once.text
    assert once.json()["once_per_customer"] is True
    await client.post(
        "/api/coupons",
        json={"code": "BIENVENIDA", "kind": "percent", "value": 20, "first_visit_only": True},
    )
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    day = a_week_ahead()
    first = await other_client.post(url, json=body(setup, at(day, 9), coupon_code="UNAVEZ"))
    assert first.status_code == 201, first.text
    again = await other_client.post(url, json=body(setup, at(day, 10), coupon_code="UNAVEZ"))
    assert again.json()["detail"] == "coupon_used"
    welcome = await other_client.post(url, json=body(setup, at(day, 11), coupon_code="BIENVENIDA"))
    assert welcome.json()["detail"] == "coupon_first_visit"
    newcomer = await other_client.post(
        url,
        json={
            **body(setup, at(day, 11), coupon_code="BIENVENIDA"),
            "customer": customer(phone="+5491100000123"),
        },
    )
    assert newcomer.status_code == 201, newcomer.text


async def test_the_agenda_says_what_is_left_to_pay(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    params = {"from": at(day, 0), "to": at(day, 23)}
    [booking] = (await client.get("/api/bookings", params=params)).json()
    assert booking["rest_due_minor"] == 1_000_000
    await client.post(
        f"/api/bookings/{booking['id']}/counter-payments",
        json={"method": "cash", "amount_minor": 400_000},
    )
    [booking] = (await client.get("/api/bookings", params=params)).json()
    assert booking["rest_due_minor"] == 600_000
