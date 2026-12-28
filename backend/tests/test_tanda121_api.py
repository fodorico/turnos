"""Tanda 121: a customer's own prices and lengths, family and levels, time polls, purchase orders
and stock moves, rules against no-shows, pencilled and extra bookings, more reports, segments,
scheduled campaigns, payment links, the checklist, copying hours and the panel's search."""

from datetime import datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, book, customer, set_up_business


async def free_setup(client: AsyncClient) -> dict[str, Any]:
    return await set_up_business(client, deposit_kind="none", deposit_value=0)


async def panel_id(client: AsyncClient, made: dict[str, Any]) -> int:
    starts = datetime.fromisoformat(made["starts_at"])
    found = await client.get(
        "/api/bookings",
        params={
            "from": (starts - timedelta(minutes=1)).isoformat(),
            "to": (starts + timedelta(minutes=1)).isoformat(),
        },
    )
    return int(
        next(
            b
            for b in found.json()
            if b["starts_at"] == made["starts_at"]
            or datetime.fromisoformat(b["starts_at"]) == starts
        )["id"]
    )


async def new_customer(client: AsyncClient, name: str, phone: str) -> int:
    made = await client.post(
        "/api/customers/import", json={"csv": f"nombre,telefono\n{name},{phone}\n"}
    )
    assert made.status_code == 200, made.text
    found = (await client.get("/api/customers", params={"search": name})).json()
    return int(found[0]["id"])


async def ana_id(client: AsyncClient) -> int:
    found = (await client.get("/api/customers", params={"search": "Ana"})).json()
    return int(found[0]["id"])


async def test_own_price_and_length(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    cid = await ana_id(client)
    sid = setup["service"]["id"]
    saved = await client.put(
        f"/api/customers/{cid}/service-prefs/{sid}",
        json={"duration_minutes": 90, "price_minor": 800_000, "note": "Pelo largo"},
    )
    assert saved.status_code == 200, saved.text
    assert saved.json()["list_price_minor"] == 1_000_000
    assert len((await client.get("/api/service-prefs")).json()) == 1
    # Online, the same phone gets its own price and length.
    second = await book(other_client, setup, at(day + timedelta(days=1), 9))
    assert second["price_minor"] == 800_000
    starts = datetime.fromisoformat(second["starts_at"])
    ends = datetime.fromisoformat(second["ends_at"])
    assert ends - starts == timedelta(minutes=90)
    # And in the panel.
    panel = await client.post(
        "/api/bookings",
        json={
            "service_id": sid,
            "resource_id": setup["resource_id"],
            "starts_at": at(day + timedelta(days=2), 10),
            "customer": customer(),
        },
    )
    assert panel.status_code == 201, panel.text
    assert panel.json()["price_minor"] == 800_000
    extras = (await client.get(f"/api/customers/{cid}/extras")).json()
    assert extras["prefs"][0]["note"] == "Pelo largo"
    # Both empty removes it.
    gone = await client.put(f"/api/customers/{cid}/service-prefs/{sid}", json={})
    assert gone.status_code == 200 and gone.json() is None
    assert first["price_minor"] == 1_000_000


async def test_family_and_tiers(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    day = a_week_ahead()
    booked = await book(other_client, setup, at(day, 9))
    parent = await ana_id(client)
    kid = await new_customer(client, "Tomi Gómez", "1144445555")
    linked = await client.put(f"/api/customers/{kid}/family", json={"family_of_id": parent})
    assert linked.status_code == 200
    loop = await client.put(f"/api/customers/{parent}/family", json={"family_of_id": kid})
    assert loop.status_code == 422 and loop.json()["detail"] == "family_loop"
    extras = (await client.get(f"/api/customers/{parent}/extras")).json()
    assert [m["full_name"] for m in extras["family"]] == ["Tomi Gómez"]
    assert (await client.get(f"/api/customers/{kid}/extras")).json()["family_of"]["id"] == parent
    # Levels: what they spent in the year, with a discount for gold.
    await client.patch(
        "/api/business",
        json={"tier_silver_minor": 500_000, "tier_gold_minor": 900_000, "tier_gold_percent": 10},
    )
    assert (await client.get(f"/api/customers/{parent}/extras")).json()["tier"] == ""
    bid = await panel_id(client, booked)
    await client.post(f"/api/bookings/{bid}/status", json={"status": "completed"})
    extras = (await client.get(f"/api/customers/{parent}/extras")).json()
    assert extras["tier"] == "gold" and extras["tier_percent"] == 10
    again = await book(other_client, setup, at(day + timedelta(days=1), 9))
    assert again["price_minor"] == 900_000
    assert again["tier"] == "gold"


async def test_time_polls(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    day = a_week_ahead()
    created = await client.post(
        "/api/polls",
        json={
            "title": "Taller de peinados",
            "options": [
                {"starts_at": at(day, 18), "minutes": 90, "cap": 1},
                {"starts_at": at(day + timedelta(days=1), 18), "minutes": 90},
            ],
            "resource_id": setup["resource_id"],
        },
    )
    assert created.status_code == 201, created.text
    poll = created.json()
    assert poll["url"].endswith(f"/encuesta/{poll['code']}")
    code = poll["code"]
    page = await other_client.get(f"/api/public/polls/{code}")
    assert page.json()["title"] == "Taller de peinados" and not page.json()["closed"]
    vote = await other_client.post(
        f"/api/public/polls/{code}/vote",
        json={"customer": customer(), "picks": [{"i": 0}, {"i": 1, "maybe": True}]},
    )
    assert vote.status_code == 200, vote.text
    assert vote.json()["options"][0]["yes"] == 1 and vote.json()["options"][1]["maybe"] == 1
    # The first time is full now.
    full = await other_client.post(
        f"/api/public/polls/{code}/vote",
        json={"customer": customer(full_name="Luis Paz", phone="1166667777"), "picks": [{"i": 0}]},
    )
    assert full.status_code == 409 and full.json()["detail"] == "option_full"
    none = await other_client.post(
        f"/api/public/polls/{code}/vote",
        json={
            "customer": customer(full_name="Luis Paz", phone="1166667777"),
            "none_fit": True,
            "comment": "Mejor un sábado",
        },
    )
    assert none.status_code == 200
    nothing = await other_client.post(
        f"/api/public/polls/{code}/vote", json={"customer": customer()}
    )
    assert nothing.status_code == 422
    read = (await client.get("/api/polls")).json()[0]
    assert read["votes"] == 2 and read["none_fit"] == 1
    assert read["options"][0]["names"] == ["Ana Gómez"]
    closed = await client.post(f"/api/polls/{poll['id']}/close", json={"chosen": 0})
    assert closed.status_code == 200, closed.text
    assert closed.json()["told"] == 2 and closed.json()["blocked"]
    late = await other_client.post(
        f"/api/public/polls/{code}/vote", json={"customer": customer(), "picks": [{"i": 1}]}
    )
    assert late.status_code == 409 and late.json()["detail"] == "poll_closed"
    # The chosen time is taken in the agenda.
    free = (
        await other_client.get(
            f"/api/public/businesses/{setup['slug']}/availability",
            params={"service_id": setup["service"]["id"], "day": day.isoformat()},
        )
    ).json()
    assert all("18:" not in s["starts_at"] for s in free.get("slots", []))
    assert (await client.delete(f"/api/polls/{poll['id']}")).status_code == 204


async def test_stock_orders_and_moves(client: AsyncClient) -> None:
    await free_setup(client)
    product = (
        await client.post(
            "/api/products",
            json={
                "name": "Shampoo",
                "price_minor": 500_000,
                "stock": 2,
                "low_stock_at": 3,
                "cost_minor": 200_000,
                "supplier": "Distri Sur",
            },
        )
    ).json()
    pid = product["id"]
    made = await client.post("/api/purchase-orders/from-shopping-list")
    assert made.status_code == 201, made.text
    order = made.json()[0]
    assert order["supplier"] == "Distri Sur" and order["lines"][0]["quantity"] == 4
    assert "Shampoo" in order["message"]
    sent = await client.post(f"/api/purchase-orders/{order['id']}/send")
    assert sent.json()["sent_at"] is not None
    other = await client.post(
        "/api/purchase-orders",
        json={
            "supplier": "Otro",
            "lines": [{"product_id": pid, "quantity": 10, "cost_minor": 250_000}],
        },
    )
    assert other.status_code == 201
    received = await client.post(f"/api/purchase-orders/{other.json()['id']}/receive")
    assert received.status_code == 200
    again = await client.post(f"/api/purchase-orders/{other.json()['id']}/receive")
    assert again.status_code == 409
    products = (await client.get("/api/products")).json()
    shampoo = next(p for p in products if p["id"] == pid)
    assert shampoo["stock"] == 12 and shampoo["cost_minor"] == 250_000
    loss = await client.post(
        f"/api/products/{pid}/adjust", json={"change": -1, "reason": "breakage", "note": "Se cayó"}
    )
    assert loss.status_code == 200 and loss.json()["cost_minor"] == 250_000
    count = await client.post(f"/api/products/{pid}/adjust", json={"counted": 9})
    assert count.json()["change"] == -2 and count.json()["reason"] == "count"
    sale = await client.post(
        "/api/product-sales", json={"product_id": pid, "quantity": 1, "method": "cash"}
    )
    assert sale.status_code == 201, sale.text
    moves = (await client.get(f"/api/products/{pid}/moves")).json()
    assert [m["reason"] for m in moves] == ["sale", "count", "breakage", "purchase"]
    report = (await client.get("/api/reports/stock")).json()
    assert report["units"] == 8
    assert report["value_cost_minor"] == 8 * 250_000
    assert report["losses_minor"] == 250_000
    csv = await client.get("/api/products/export.csv")
    assert csv.status_code == 200 and "Shampoo" in csv.text
    assert "Rotura" in (await client.get("/api/stock-moves/export.csv")).text
    imported = await client.post(
        "/api/products/import",
        json={"csv": "nombre;precio;stock\nShampoo;6000;20\nCrema;1.500,50;\n;10;1\n"},
    )
    assert imported.status_code == 200, imported.text
    assert imported.json()["created"] == 1 and imported.json()["updated"] == 1
    assert len(imported.json()["skipped"]) == 1


async def test_booking_rules(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="percent", deposit_value=10)
    day = a_week_ahead()
    slug = setup["slug"]
    sid = setup["service"]["id"]
    first = await book(other_client, setup, at(day, 9))
    assert first["deposit_minor"] == 100_000
    # A no-show raises the next deposit by 20 points.
    await client.patch("/api/business", json={"no_show_deposit_percent": 20})
    first_id = await panel_id(client, first)
    await client.post(f"/api/bookings/{first_id}/status", json={"status": "confirmed"})
    missed = await client.post(f"/api/bookings/{first_id}/status", json={"status": "no_show"})
    assert missed.status_code == 200, missed.text
    second = await book(other_client, setup, at(day, 11))
    assert second["deposit_minor"] == 300_000
    # A debt (the no-show fee) blocks booking online.
    await client.patch("/api/business", json={"no_show_fee_minor": 50_000})
    second_id = await panel_id(client, second)
    await client.post(f"/api/bookings/{second_id}/status", json={"status": "confirmed"})
    await client.post(f"/api/bookings/{second_id}/status", json={"status": "no_show"})
    await client.patch("/api/business", json={"block_with_debt": True})
    blocked = await other_client.post(
        f"/api/public/businesses/{slug}/bookings",
        json={"service_id": sid, "starts_at": at(day, 12), "customer": customer()},
    )
    assert blocked.status_code == 403 and blocked.json()["detail"] == "unpaid_charges"
    # New customers: not too soon, and a few a day.
    await client.patch(
        "/api/business", json={"new_customer_notice_hours": 48, "new_customers_daily": 1}
    )
    soon = await other_client.post(
        f"/api/public/businesses/{slug}/bookings",
        json={
            "service_id": sid,
            "starts_at": at(datetime.now(TZ).date() + timedelta(days=1), 10),
            "customer": customer(full_name="Nueva Uno", phone="1100001111"),
        },
    )
    assert soon.status_code == 422 and soon.json()["detail"] == "too_soon_for_new"
    later = day + timedelta(days=2)
    one = await other_client.post(
        f"/api/public/businesses/{slug}/bookings",
        json={
            "service_id": sid,
            "starts_at": at(later, 9),
            "customer": customer(full_name="Nueva Uno", phone="1100001111"),
        },
    )
    assert one.status_code == 201, one.text
    two = await other_client.post(
        f"/api/public/businesses/{slug}/bookings",
        json={
            "service_id": sid,
            "starts_at": at(later, 11),
            "customer": customer(full_name="Nueva Dos", phone="1100002222"),
        },
    )
    assert two.status_code == 409 and two.json()["detail"] == "new_customers_full"


async def test_cleanup_minutes(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    day = a_week_ahead()
    await client.patch(f"/api/resources/{setup['resource_id']}", json={"cleanup_minutes": 30})
    await book(other_client, setup, at(day, 9))
    free = (
        await other_client.get(
            f"/api/public/businesses/{setup['slug']}/availability",
            params={"service_id": setup["service"]["id"], "day": day.isoformat()},
        )
    ).json()
    starts = [
        datetime.fromisoformat(s["starts_at"]).astimezone(TZ).strftime("%H:%M")
        for s in free["slots"]
    ]
    assert "10:00" not in starts and "10:30" in starts


async def test_pencil_overbook_restore_history(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await free_setup(client)
    day = a_week_ahead()
    body = {
        "service_id": setup["service"]["id"],
        "resource_id": setup["resource_id"],
        "starts_at": at(day, 9),
        "customer": customer(),
    }
    pencil = await client.post("/api/bookings", json={**body, "tentative": True})
    assert pencil.status_code == 201, pencil.text
    assert pencil.json()["tentative_until"] is not None
    over = await client.post(
        "/api/bookings", json={**body, "overbook": True, "customer": customer(phone="1177778888")}
    )
    assert over.status_code == 409 and over.json()["detail"] == "overbook_off"
    await client.patch("/api/business", json={"overbook_daily": 1})
    over = await client.post(
        "/api/bookings", json={**body, "overbook": True, "customer": customer(phone="1177778888")}
    )
    assert over.status_code == 201, over.text and over.json()["overbooked"]
    full = await client.post(
        "/api/bookings", json={**body, "overbook": True, "customer": customer(phone="1188889999")}
    )
    assert full.json()["detail"] == "overbook_full"
    bid = pencil.json()["id"]
    confirmed = await client.post(f"/api/bookings/{bid}/confirm-pencil")
    assert confirmed.json()["tentative_until"] is None
    # Cancelled, it comes back while its time is free.
    await client.post(f"/api/bookings/{bid}/status", json={"status": "cancelled"})
    restored = await client.post(f"/api/bookings/{bid}/restore")
    assert restored.status_code == 200, restored.text
    assert restored.json()["status"] == "confirmed"
    history = (await client.get(f"/api/bookings/{bid}/history")).json()
    assert history[0]["what"] == "Cargado en el panel"
    assert any("cancelado" in h["what"] for h in history)
    # A team note with @Rosa tells Rosa (when she has a phone).
    await client.patch(f"/api/resources/{setup['resource_id']}", json={"phone": "1199990000"})
    await client.put(f"/api/bookings/{bid}/staff-note", json={"note": "@Rosa traer la tintura"})
    messages = (await client.get("/api/staff-messages")).json()
    assert any(m["kind"] == "mention" for m in messages)


async def test_pay_links_and_refund(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="percent", deposit_value=30)
    created = await client.post(
        "/api/pay-links", json={"concept": "Taller de maquillaje", "amount_minor": 1_500_000}
    )
    assert created.status_code == 201, created.text
    link = created.json()
    assert link["status"] == "open" and "/cobro/" in link["url"]
    public = await other_client.get(f"/api/public/pay-links/{link['code']}")
    assert public.json()["concept"] == "Taller de maquillaje"
    paid = await other_client.post(
        f"/api/public/pay-links/{link['code']}/pay", json={"full_name": "Ana Gómez"}
    )
    assert paid.status_code == 200 and paid.json()["status"] == "paid"
    twice = await other_client.post(
        f"/api/public/pay-links/{link['code']}/pay", json={"full_name": "Ana Gómez"}
    )
    assert twice.status_code == 409
    assert (await client.delete(f"/api/pay-links/{link['id']}")).status_code == 409
    # A partial refund of a paid deposit.
    booked = await book(other_client, setup, at(a_week_ahead(), 9))
    reference = str(booked["checkout_url"]).split("/pagar/")[1].split("?")[0]
    await other_client.post(f"/api/payments/mock/{reference}", json={"approved": True})
    bookings = (await client.get("/api/bookings/search", params={"q": "Ana"})).json()
    bid = await panel_id(client, booked)
    too_much = await client.post(f"/api/bookings/{bid}/refund-part", json={"amount_minor": 10**9})
    assert too_much.status_code == 422
    part = await client.post(f"/api/bookings/{bid}/refund-part", json={"amount_minor": 100_000})
    assert part.status_code == 200, part.text
    assert part.json()["refunded_minor"] == 100_000
    assert bookings is not None


async def test_checklist_todos_hours_budget(client: AsyncClient) -> None:
    setup = await free_setup(client)
    item = await client.post("/api/checklist", json={"text": "Prender las luces"})
    assert item.status_code == 201
    await client.post("/api/checklist", json={"text": "Cerrar la caja", "part": "close"})
    today = datetime.now(TZ).date().isoformat()
    ticked = await client.post(
        f"/api/checklist/{item.json()['id']}/tick", json={"day": today, "done": True}
    )
    assert ticked.json()["done"] and ticked.json()["by"]
    items = (await client.get("/api/checklist")).json()
    assert sum(1 for i in items if i["done"]) == 1 and len(items) == 2
    history = (await client.get("/api/checklist/history", params={"days": 7})).json()
    assert history[0]["done"] == 1 and history[0]["total"] == 2
    # A weekly to-do comes back when done.
    todo = await client.post(
        "/api/todos", json={"text": "Pedir toallas", "due_on": today, "repeat": "weekly"}
    )
    await client.patch(f"/api/todos/{todo.json()['id']}", json={"done": True})
    todos = (await client.get("/api/todos")).json()
    assert any(t["text"] == "Pedir toallas" and t["done_at"] is None for t in todos)
    # Copy the hours to another professional.
    other = (await client.post("/api/resources", json={"name": "Juan"})).json()
    copied = await client.post(
        f"/api/resources/{setup['resource_id']}/hours/copy", json={"to": [other["id"]]}
    )
    assert copied.json()["copied"] == 1
    resources = (await client.get("/api/resources")).json()
    juan = next(r for r in resources if r["id"] == other["id"])
    assert len(juan["hours"]) == 7
    # Budgets by category.
    await client.patch("/api/business", json={"expense_budgets": {"Insumos": 100_000}})
    await client.post(
        "/api/expenses",
        json={
            "day": today,
            "category": "Insumos",
            "description": "Tintura",
            "amount_minor": 150_000,
        },
    )
    budget = (await client.get("/api/expenses/budget")).json()
    assert budget["lines"][0]["over"] and budget["lines"][0]["spent_minor"] == 150_000


async def test_reports_search_previews(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    day = a_week_ahead()
    booked = await book(other_client, setup, at(day, 9))
    await client.post(
        f"/api/bookings/{await panel_id(client, booked)}/status", json={"status": "completed"}
    )
    cancelled = await book(other_client, setup, at(day, 11))
    await client.post(
        f"/api/bookings/{await panel_id(client, cancelled)}/status",
        json={"status": "cancelled", "reason": "Se enfermó"},
    )
    report = await client.get(
        "/api/reports/more",
        params={"from": day.isoformat(), "to": (day + timedelta(days=1)).isoformat()},
    )
    assert report.status_code == 200, report.text
    data = report.json()
    assert sum(d["bookings"] for d in data["by_weekday"]) == 1
    assert data["team"][0]["name"] == "Rosa" and data["team"][0]["revenue_minor"] == 1_000_000
    assert data["ticket_new_minor"] == 1_000_000
    assert data["incomplete_customers"] >= 1
    assert len(data["retention"]) == 6
    incomplete = (await client.get("/api/customers/incomplete")).json()
    assert "email" in incomplete[0]["missing"]
    hits = (await client.get("/api/search", params={"q": "Ana"})).json()
    assert {h["kind"] for h in hits} >= {"customer"}
    assert any(
        h["kind"] == "service"
        for h in (await client.get("/api/search", params={"q": "Cort"})).json()
    )
    previews = (await client.get("/api/business/message-previews")).json()
    assert any(p["kind"] == "reminder" and "Corte" in p["body"] for p in previews)


async def test_segments_templates_campaigns(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead(), 9),
            "customer": customer(accepts_marketing=True),
        },
    )
    segment = await client.post("/api/segments", json={"name": "Todos"})
    assert segment.status_code == 201 and segment.json()["recipients"] == 1
    template = await client.post(
        "/api/campaign-templates", json={"name": "Promo", "body": "Hola {nombre}, 10% off"}
    )
    assert template.status_code == 201
    later = (datetime.now(TZ) + timedelta(days=2)).isoformat()
    campaign = await client.post(
        "/api/campaigns", json={"body": "Hola {nombre}, 10% off", "send_at": later}
    )
    assert campaign.status_code == 201, campaign.text
    assert campaign.json()["send_at"] is not None
    cancel = await client.post(f"/api/campaigns/{campaign.json()['id']}/cancel")
    assert cancel.status_code == 200 and cancel.json()["cancelled"] == 1
    again = await client.post(f"/api/campaigns/{campaign.json()['id']}/cancel")
    assert again.status_code == 409


async def test_gift_present_and_waitlist(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    slug = setup["slug"]
    await client.patch(
        "/api/business", json={"gift_card_amounts": [1_000_000], "sell_packages": True}
    )
    later = (datetime.now(TZ) + timedelta(days=3)).isoformat()
    card = await other_client.post(
        f"/api/public/businesses/{slug}/gift-cards",
        json={
            "amount_minor": 1_000_000,
            "buyer": customer(),
            "recipient": "Lu Pérez",
            "recipient_phone": "1122223333",
            "message": "Feliz cumple",
            "deliver_at": later,
        },
    )
    assert card.status_code == 201, card.text
    outbox = (await client.get("/api/notifications")).json()
    present = next(n for n in outbox if "te regaló una gift card" in n["body"])
    assert "Feliz cumple" in present["body"]
    package = (
        await client.post(
            "/api/packages",
            json={
                "name": "5 cortes",
                "service_ids": [setup["service"]["id"]],
                "sessions": 5,
                "price_minor": 4_000_000,
            },
        )
    ).json()
    bought = await other_client.post(
        f"/api/public/businesses/{slug}/packages/{package['id']}/buy",
        json={"buyer": customer(), "gift_to": {"full_name": "Lu Pérez", "phone": "1122223333"}},
    )
    assert bought.status_code == 201, bought.text
    lu = (await client.get("/api/customers", params={"search": "Lu P"})).json()[0]
    owned = (await client.get(f"/api/customers/{lu['id']}/packages")).json()
    assert owned and owned[0]["sessions_left"] == 5
    joined = await other_client.post(
        f"/api/public/businesses/{slug}/waitlist",
        json={
            "service_id": setup["service"]["id"],
            "day": a_week_ahead().isoformat(),
            "customer": customer(),
            "resource_id": setup["resource_id"],
            "from_hour": 10,
            "until_hour": 12,
        },
    )
    assert joined.status_code == 201, joined.text
    waiting = (await client.get("/api/waitlist")).json()
    assert waiting[0]["resource_name"] == "Rosa" and waiting[0]["from_hour"] == 10


async def test_shared_membership_and_nps(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    plan = (
        await client.post(
            "/api/plans", json={"name": "Club", "price_minor": 2_000_000, "discount_percent": 20}
        )
    ).json()
    await book(other_client, setup, at(a_week_ahead(), 9))
    ana = await ana_id(client)
    member = (
        await client.post("/api/memberships", json={"customer_id": ana, "plan_id": plan["id"]})
    ).json()
    partner = await new_customer(client, "Beto Gómez", "1133334444")
    shared = await client.put(
        f"/api/memberships/{member['id']}/partner", json={"family_of_id": partner}
    )
    assert shared.status_code == 200, shared.text
    memberships = (await client.get("/api/memberships")).json()
    assert memberships[0]["partner_name"] == "Beto Gómez"
    beto = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead() + timedelta(days=1), 9),
            "customer": {"full_name": "Beto Gómez", "phone": "1133334444"},
        },
    )
    assert beto.status_code == 201 and beto.json()["price_minor"] == 800_000
    # NPS with the review.
    await client.patch("/api/business", json={"ask_nps": True})
    token = beto.json()["manage_token"]
    await client.post(
        f"/api/bookings/{await panel_id(client, beto.json())}/status", json={"status": "completed"}
    )
    review = await other_client.post(
        f"/api/public/bookings/{token}/review", json={"rating": 5, "nps": 10}
    )
    assert review.status_code == 201, review.text
    today = datetime.now(TZ).date()
    report = (
        await client.get(
            "/api/reports/more",
            params={
                "from": (today - timedelta(days=1)).isoformat(),
                "to": (today + timedelta(days=1)).isoformat(),
            },
        )
    ).json()
    assert report["nps"]["answers"] == 1 and report["nps"]["score"] == 100


async def test_lapsed_pencil_frees_its_time(client: AsyncClient, engine: Any) -> None:
    from sqlalchemy import select
    from sqlalchemy.ext.asyncio import async_sessionmaker

    from app.api.toolbox import free_lapsed
    from app.bookings import now
    from app.models import Notification, NotificationKind

    setup = await free_setup(client)
    await client.patch("/api/business", json={"pencil_hours": 1})
    day = a_week_ahead()
    made = await client.post(
        "/api/bookings",
        json={
            "service_id": setup["service"]["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(day, 9),
            "customer": customer(),
            "tentative": True,
        },
    )
    bid = made.json()["id"]
    async with async_sessionmaker(engine, expire_on_commit=False)() as db:
        await free_lapsed(db, now() + timedelta(hours=2))
        await db.commit()
        reminders = (
            await db.scalars(
                select(Notification).where(
                    Notification.booking_id == bid, Notification.kind == NotificationKind.REMINDER
                )
            )
        ).all()
    assert reminders and all(r.cancelled for r in reminders)
    booking = (await client.get(f"/api/bookings/{bid}/history")).json()
    assert any("cancelado" in h["what"].lower() for h in booking)
