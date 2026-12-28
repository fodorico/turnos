"""Tanda 111: availability rules, choices when booking, the page's shop and line, and the
panel's front desk and reports."""

import base64
from datetime import datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, book, customer, set_up_business


async def times(client: AsyncClient, setup: dict[str, Any], day: Any, **params: Any) -> list[str]:
    response = await client.get(
        f"/api/public/businesses/{setup['slug']}/availability",
        params={"service_id": setup["service"]["id"], "day": day.isoformat(), **params},
    )
    assert response.status_code == 200, response.text
    return [
        datetime.fromisoformat(slot["starts_at"]).astimezone(TZ).strftime("%H:%M")
        for slot in response.json()["slots"]
    ]


async def booking_id(client: AsyncClient) -> int:
    now = datetime.now(TZ)
    found = await client.get(
        "/api/bookings",
        params={"from": now.isoformat(), "to": (now + timedelta(days=30)).isoformat()},
    )
    return int(found.json()[0]["id"])


async def post_booking(client: AsyncClient, setup: dict[str, Any], **body: Any) -> Any:
    return await client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={"service_id": setup["service"]["id"], "customer": customer(), **body},
    )


async def test_service_time_rules(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    sid = setup["service"]["id"]
    day = a_week_ahead()
    await client.patch(f"/api/services/{sid}", json={"fixed_times": ["09:00", "11:30"]})
    assert await times(other_client, setup, day) == ["09:00", "11:30"]
    await client.patch(f"/api/services/{sid}", json={"fixed_times": [], "first_slot_only": True})
    assert await times(other_client, setup, day) == ["09:00"]
    await client.patch(
        f"/api/services/{sid}", json={"first_slot_only": False, "buffer_before_minutes": 30}
    )
    await book(other_client, setup, at(day, 11))
    # 30 minutes stay free before each booking: nothing ends after 10:30, nothing starts
    # before 12:30 (12:00 ends + its 30 before).
    found = await times(other_client, setup, day)
    assert "10:00" not in found and "09:30" in found
    assert "12:00" not in found


async def test_compact_slots_and_daily_minutes(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await client.patch("/api/business", json={"compact_slots": True})
    # Empty day: only the start (9:00) and the time that ends at closing (12:00).
    assert await times(other_client, setup, day) == ["09:00", "12:00"]
    await book(other_client, setup, at(day, 9))
    assert await times(other_client, setup, day) == ["10:00", "12:00"]
    await client.patch("/api/business", json={"compact_slots": False})
    await client.patch(f"/api/resources/{setup['resource_id']}", json={"daily_minutes": 60})
    # Their hour of the day is booked.
    assert await times(other_client, setup, day) == []


async def test_balance_team_and_look_busy(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    second = (await client.post("/api/resources", json={"name": "Juan"})).json()["id"]
    hours = [{"weekday": d, "starts": "09:00", "ends": "13:00"} for d in range(7)]
    await client.put(f"/api/resources/{second}/hours", json={"hours": hours})
    await client.patch(
        f"/api/services/{setup['service']['id']}",
        json={"resource_ids": [setup["resource_id"], second]},
    )
    await client.patch("/api/business", json={"balance_team": True})
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    other = await post_booking(
        other_client,
        setup,
        starts_at=at(day, 11),
        customer=customer(phone="+54 9 11 5555-0001"),
    )
    assert other.json()["resource_id"] != first["resource_id"]
    before = await times(other_client, setup, day + timedelta(days=1))
    await client.patch("/api/business", json={"look_busy_percent": 50})
    after = await times(other_client, setup, day + timedelta(days=1))
    assert len(after) < len(before)
    assert after == await times(other_client, setup, day + timedelta(days=1))


async def test_choices_change_price_and_length(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    sid = setup["service"]["id"]
    await client.patch(
        f"/api/services/{sid}",
        json={
            "variants": [{"name": "Largo", "minutes": 60, "price_minor": 500_000}],
            "consent_text": "Acepto el tratamiento.",
            "price_options": [1_000_000, 1_500_000],
            "at_home": True,
        },
    )
    await client.patch(
        "/api/business", json={"zones": [{"name": "Palermo", "surcharge_minor": 200_000}]}
    )
    day = a_week_ahead()
    # Two hours with the long version: the last start is 11:00.
    assert (await times(other_client, setup, day, variant=0))[-1] == "11:00"
    base = {"starts_at": at(day, 9), "address": "Calle 1", "zone": "Palermo", "variant": 0}
    missing = await post_booking(other_client, setup, **base)
    assert missing.json()["detail"] == "consent_required"
    wrong = await post_booking(
        other_client, setup, **{**base, "zone": "Belgrano", "accept_consent": True}
    )
    assert wrong.json()["detail"] == "invalid_zone"
    made = await post_booking(
        other_client, setup, **base, accept_consent=True, price_option=1_500_000
    )
    assert made.status_code == 201, made.text
    # 10.000 + 5.000 (long) + 2.000 (zone) + 5.000 (chosen).
    assert made.json()["price_minor"] == 2_200_000
    assert made.json()["zone"] == "Palermo"
    ends = datetime.fromisoformat(made.json()["ends_at"]).astimezone(TZ)
    assert ends.strftime("%H:%M") == "11:00"


async def test_discounts_for_groups_and_early(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    sid = setup["service"]["id"]
    await client.patch(f"/api/services/{sid}", json={"capacity": 5, "group_discount_percent": 10})
    quote = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/quote", json={"service_id": sid, "seats": 2}
    )
    assert quote.json()["price_minor"] == 1_800_000
    await client.patch("/api/business", json={"early_percent": 20, "early_days": 5})
    early = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/quote",
        json={"service_id": sid, "starts_at": at(a_week_ahead(), 9)},
    )
    assert early.json()["price_minor"] == 800_000


async def test_weekly_repeat_and_products(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    sid = setup["service"]["id"]
    await client.patch(f"/api/services/{sid}", json={"weekly_repeat_max": 3})
    product = await client.post(
        "/api/products", json={"name": "Shampoo", "price_minor": 300_000, "online": True}
    )
    assert product.status_code == 201, product.text
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["products"][0]["name"] == "Shampoo"
    day = a_week_ahead()
    made = await post_booking(
        other_client,
        setup,
        starts_at=at(day, 9),
        repeat_weeks=2,
        products=[{"id": product.json()["id"], "quantity": 2}],
    )
    assert made.status_code == 201, made.text
    assert len(made.json()["repeated"]) == 2
    assert made.json()["products"][0]["quantity"] == 2
    too_many = await post_booking(other_client, setup, starts_at=at(day, 11), repeat_weeks=4)
    assert too_many.json()["detail"] == "too_many_weeks"


async def test_requests_and_open_spots(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    sid = setup["service"]["id"]
    day = a_week_ahead()
    await client.patch("/api/business", json={"open_matches": True})
    made = await post_booking(
        other_client, setup, starts_at=at(day, 9), open_spots=2, open_note="Nivel medio"
    )
    spots = (await other_client.get(f"/api/public/businesses/{setup['slug']}/open-spots")).json()
    assert spots[0]["spots"] == 2 and spots[0]["note"] == "Nivel medio"
    token = made.json()["manage_token"]
    closed = await other_client.post(f"/api/public/bookings/{token}/open-spots", json={"spots": 0})
    assert closed.json()["open_spots"] == 0
    await client.patch(f"/api/services/{sid}", json={"request_only": True})
    refused = await post_booking(other_client, setup, starts_at=at(day, 11))
    assert refused.json()["detail"] == "request_only"
    asked = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/requests",
        json={
            "service_id": sid,
            "day": day.isoformat(),
            "part_of_day": "morning",
            "customer": customer(),
            "note": "Pérdida en la cocina",
        },
    )
    assert asked.status_code == 201, asked.text
    [entry] = (await client.get("/api/waitlist")).json()
    assert entry["request"] is True and entry["note"] == "Pérdida en la cocina"


async def test_shop_line_and_quotes(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client)
    slug = setup["slug"]
    await client.patch(
        "/api/business",
        json={
            "gift_card_amounts": [500_000],
            "sell_packages": True,
            "queue_enabled": True,
            "listed": True,
            "kind": "Peluquería",
            "city": "Rosario",
        },
    )
    wrong = await other_client.post(
        f"/api/public/businesses/{slug}/gift-cards",
        json={"amount_minor": 100_000, "buyer": customer()},
    )
    assert wrong.json()["detail"] == "invalid_amount"
    card = await other_client.post(
        f"/api/public/businesses/{slug}/gift-cards",
        json={"amount_minor": 500_000, "buyer": customer(), "recipient": "Mamá"},
    )
    assert card.status_code == 201 and card.json()["recipient"] == "Mamá"
    package = await client.post(
        "/api/packages",
        json={
            "name": "4 cortes",
            "service_ids": [setup["service"]["id"]],
            "sessions": 4,
            "price_minor": 3_000_000,
            "valid_days": 90,
        },
    )
    assert package.status_code == 201, package.text
    # The page lists the package with its id, which is how the web and the app buy it.
    page = (await other_client.get(f"/api/public/businesses/{slug}")).json()
    assert [p["id"] for p in page["packages"]] == [package.json()["id"]]
    bought = await other_client.post(
        f"/api/public/businesses/{slug}/packages/{package.json()['id']}/buy",
        json={"buyer": customer()},
    )
    assert bought.json()["sessions_left"] == 4
    found = (await other_client.get("/api/public/explore", params={"city": "rosa"})).json()
    assert found[0]["slug"] == slug
    joined = await other_client.post(f"/api/public/businesses/{slug}/queue", json={"name": "Leo"})
    second = await other_client.post(f"/api/public/businesses/{slug}/queue", json={"name": "Ema"})
    place = await other_client.get(f"/api/public/queue/{second.json()['token']}")
    assert place.json()["ahead"] == 1
    [leo, _] = (await client.get("/api/queue")).json()
    called = await client.post(f"/api/queue/{leo['id']}/call")
    assert called.json()["status"] == "called"
    assert (await other_client.get(f"/api/public/queue/{joined.json()['token']}")).json()[
        "status"
    ] == "called"
    quote = await client.post(
        "/api/quotes",
        json={
            "customer_name": "Ana Gómez",
            "items": [
                {"name": "Color", "price_minor": 1_000},
                {"name": "Corte", "price_minor": 500},
            ],
        },
    )
    assert quote.json()["total_minor"] == 1_500
    shown = await other_client.get(f"/api/public/quotes/{quote.json()['code']}")
    assert shown.json()["total_minor"] == 1_500 and shown.json()["customer_name"] == "Ana"
    await other_client.post(f"/api/public/businesses/{slug}/view")
    await other_client.post(f"/api/public/businesses/{slug}/view")
    today = datetime.now(TZ).date().isoformat()
    report = (await client.get("/api/reports", params={"from": today, "to": today})).json()
    assert report["extras"]["page_views"] == 2
    assert report["extras"]["online_gift_cards"] == 1
    assert report["extras"]["online_packages"] == 1


async def test_from_the_booking_link(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client)
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    token = made["manage_token"]
    png = base64.b64encode(b"\x89PNG\r\n\x1a\n" + b"0" * 20).decode()
    sent = await other_client.post(
        f"/api/public/bookings/{token}/photos",
        json={"kind": "transfer", "content_type": "image/png", "data": png},
    )
    assert sent.json()["transfer_sent"] is True
    bad = await other_client.post(
        f"/api/public/bookings/{token}/photos",
        json={"kind": "reference", "content_type": "image/jpeg", "data": png},
    )
    assert bad.json()["detail"] == "invalid_photo"
    [photo] = (await client.get(f"/api/bookings/{await booking_id(client)}/photos")).json()
    picture = await client.get(f"/api/photos/{photo['id']}")
    assert picture.headers["content-type"] == "image/png"
    earlier = await other_client.post(f"/api/public/bookings/{token}/earlier")
    assert earlier.json()["waiting_earlier"] is True
    forget = await other_client.post(f"/api/public/bookings/{token}/forget")
    assert forget.json()["deletion_requested"] is True
    assert made["visit_number"] == 1
    tip = await other_client.post(f"/api/public/bookings/{token}/tip", json={"amount_minor": 500})
    assert tip.json()["detail"] == "not_completed"


async def test_front_desk(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        f"/api/resources/{setup['resource_id']}",
        json={"phone": "+54 9 11 4444-0000", "notify_new": True},
    )
    today = datetime.now(TZ).date()
    await book(other_client, setup, at(today + timedelta(days=1), 9))
    messages = (await client.get("/api/staff-messages")).json()
    assert messages[0]["kind"] == "new_booking"
    tomorrow = await client.post("/api/team/tomorrow")
    assert tomorrow.json()["sent"] == 1
    asked = await client.post(
        "/api/bookings/ask-confirm", json={"day": (today + timedelta(days=1)).isoformat()}
    )
    assert asked.json()["sent"] == 1
    bid = await booking_id(client)
    started = await client.post(f"/api/bookings/{bid}/start")
    assert started.json()["started_at"] is not None
    finished = await client.post(f"/api/bookings/{bid}/finish")
    assert finished.json()["finished_at"] is not None
    clock_in = await client.post("/api/team/clock")
    assert clock_in.json()["out_at"] is None
    month = (await client.get("/api/team/clock")).json()
    assert month["people"][0]["working"] is True
    imported = await client.post(
        "/api/services/import",
        json={"csv": "nombre;duracion;precio\nBarba;30;$5.000\nCorte;60;10000\nMal;x;1"},
    )
    assert imported.json() == {"created": 1, "skipped": 2}
    [ana] = (await client.get("/api/customers")).json()
    erase = await client.post(f"/api/customers/{ana['id']}/erase")
    assert erase.json()["detail"] == "has_upcoming"


async def test_time_off_requests_and_credit(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    asked = await client.post(
        f"/api/resources/{setup['resource_id']}/time-off",
        json={"starts_at": at(day, 9), "ends_at": at(day, 13), "request": True},
    )
    # The owner's own request blocks at once.
    assert asked.json()["pending"] is False
    await client.patch("/api/business", json={"refund_as_credit": True, "cancel_until_hours": 1})
    made = await book(other_client, setup, at(day + timedelta(days=1), 9))
    token = made["manage_token"]
    links = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert links["status"] == "pending_deposit"
