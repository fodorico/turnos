"""Tanda 112: the walk-in line's new rules, fees owed, memberships, supplies, a customer's
formulas and files, links that work once, the owner's new reports and the customer's link."""

import base64
from datetime import datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, book, customer, set_up_business

PNG = base64.b64encode(b"\x89PNG\r\n\x1a\n" + b"0" * 20).decode()


async def free_setup(client: AsyncClient) -> dict[str, Any]:
    return await set_up_business(client, deposit_kind="none", deposit_value=0)


async def test_walk_in_line_rules(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    slug = setup["slug"]
    await client.patch("/api/business", json={"queue_enabled": True, "queue_minutes_each": 15})
    first = await other_client.post(
        f"/api/public/businesses/{slug}/queue", json={"name": "Pedro", "phone": "111"}
    )
    assert first.status_code == 201, first.text
    assert first.json()["number"] == 1
    second = await other_client.post(
        f"/api/public/businesses/{slug}/queue", json={"name": "Luis", "phone": "222"}
    )
    assert second.json()["position"] == 2 and second.json()["wait_minutes"] == 15
    # Preferential goes before everyone who isn't.
    third = await other_client.post(
        f"/api/public/businesses/{slug}/queue",
        json={"name": "Elsa", "phone": "333", "preferential": True},
    )
    assert third.json()["position"] == 1 and third.json()["number"] == 3
    line = (await client.get("/api/queue")).json()
    assert [e["name"] for e in line] == ["Elsa", "Pedro", "Luis"]
    # The team moves Luis up and writes someone in by hand.
    luis = next(e for e in line if e["name"] == "Luis")
    await client.post(f"/api/queue/{luis['id']}/up")
    added = await client.post("/api/queue", json={"name": "Tito"})
    assert added.status_code == 201
    assert [e["name"] for e in (await client.get("/api/queue")).json()] == [
        "Elsa",
        "Luis",
        "Pedro",
        "Tito",
    ]
    # Calling the next one tells whoever has one ahead (simulated).
    assert (await client.post("/api/queue-tools/next")).status_code == 200
    messages = (await client.get("/api/staff-messages")).json()
    assert any(m["kind"] == "queue_next" and m["to"] == "111" for m in messages)
    # Those with a phone are kept as customers.
    customers = (await client.get("/api/customers", params={"search": "Pedro"})).json()
    assert any(c["full_name"] == "Pedro" for c in customers)
    # Closed for today, full, and past its last time.
    await client.post("/api/queue-tools/close")
    closed = await other_client.post(f"/api/public/businesses/{slug}/queue", json={"name": "Z"})
    assert closed.status_code == 409 and closed.json()["detail"] == "queue_closed"
    await client.post("/api/queue-tools/open")
    await client.patch("/api/business", json={"queue_max": 2})
    full = await other_client.post(f"/api/public/businesses/{slug}/queue", json={"name": "Z"})
    assert full.json()["detail"] == "queue_full"
    await client.patch("/api/business", json={"queue_max": 0, "queue_until": "00:00"})
    late = await other_client.post(f"/api/public/businesses/{slug}/queue", json={"name": "Z"})
    if datetime.now(TZ).strftime("%H:%M") > "00:00":
        assert late.json()["detail"] == "queue_late"
    report = (await client.get("/api/queue/report")).json()
    assert report["joined"] == 4 and report["preferential"] == 1
    assert (await client.get("/api/queue/free-now")).status_code == 200
    assert len((await client.get("/api/queue/today")).json()) == 4
    place = await other_client.get(f"/api/public/queue/{first.json()['token']}")
    assert place.json()["number"] == 1


async def test_walk_in_days_close_online(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    day = a_week_ahead()
    await client.patch("/api/business", json={"walk_in_weekdays": [day.weekday()]})
    made = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 10),
            "customer": customer(),
        },
    )
    assert made.status_code == 409 and made.json()["detail"] == "walk_ins_only"
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["walk_in_weekdays"] == [day.weekday()]


async def test_fees_for_late_cancel_and_no_show(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await free_setup(client)
    await client.patch(
        "/api/business",
        json={
            "late_cancel_hours": 168,
            "late_cancel_fee_minor": 200000,
            "no_show_fee_minor": 300000,
            "fee_staff_percent": 50,
            "cancel_until_hours": 1,
        },
    )
    # Six days ahead is always inside the 168 hours, whatever time the test runs.
    day = a_week_ahead() - timedelta(days=1)
    made = await book(other_client, setup, at(day, 9))
    token = made["manage_token"]
    view = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert view["cancel_fee_minor"] == 200000
    cancelled = await other_client.post(f"/api/public/bookings/{token}/cancel", json={})
    assert cancelled.status_code == 200, cancelled.text
    assert cancelled.json()["debt_minor"] == 200000
    second = await book(other_client, setup, at(day, 11))
    found = await client.get(
        "/api/bookings",
        params={"from": at(day, 0), "to": at(day + timedelta(days=1), 0)},
    )
    target = next(b for b in found.json() if b["status"] == "confirmed")
    await client.post(f"/api/bookings/{target['id']}/status", json={"status": "no_show"})
    charges = (await client.get("/api/charges")).json()
    assert sorted(c["amount_minor"] for c in charges) == [200000, 300000]
    assert all(c["staff_minor"] == c["amount_minor"] // 2 for c in charges)
    flags = (await client.get("/api/club/flags")).json()
    assert list(flags["debts"].values()) == [500000]
    late = next(c for c in charges if c["kind"] == "late_cancel")
    paid = await client.post(f"/api/charges/{late['id']}/pay", json={"method": "cash"})
    assert paid.json()["paid_at"] is not None
    assert (await client.get("/api/other-income")).json()[0]["amount_minor"] == 200000
    # Correcting the no-show waives its fee.
    await client.post(f"/api/bookings/{target['id']}/status", json={"status": "completed"})
    assert (await client.get("/api/charges")).json() == []
    report = (await client.get("/api/charges/report")).json()
    assert report["paid_minor"] == 200000 and report["waived_minor"] == 300000
    assert report["staff"][0]["amount_minor"] == 100000
    notices = (await client.get("/api/notifications")).json()
    assert sum(1 for n in notices if n["kind"] == "charge") == 2
    assert second["manage_token"]


async def test_memberships(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    plan = await client.post(
        "/api/plans",
        json={
            "name": "Mensual",
            "price_minor": 2000000,
            "discount_percent": 20,
            "included_per_month": 1,
            "online": True,
        },
    )
    assert plan.status_code == 201, plan.text
    plans = (await other_client.get(f"/api/public/businesses/{setup['slug']}/plans")).json()
    assert plans[0]["name"] == "Mensual"
    joined = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/plans/{plan.json()['id']}/join",
        json={"customer": customer()},
    )
    assert joined.status_code == 201, joined.text
    again = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/plans/{plan.json()['id']}/join",
        json={"customer": customer()},
    )
    assert again.status_code == 409
    day = datetime.now(TZ).date() + timedelta(days=2)
    first = await book(other_client, setup, at(day, 9))
    # The plan includes one booking a month: it's free.
    assert first["price_minor"] == 0
    view = (await other_client.get(f"/api/public/bookings/{first['manage_token']}")).json()
    assert view["membership_name"] == "Mensual"
    second = await book(other_client, setup, at(day, 11))
    assert second["price_minor"] == 800000
    memberships = (await client.get("/api/memberships")).json()
    assert memberships[0]["plan_name"] == "Mensual"
    mid = memberships[0]["id"]
    paused = (await client.post(f"/api/memberships/{mid}/pause")).json()
    assert paused["paused"] is True
    assert (await client.post(f"/api/memberships/{mid}/resume")).json()["paused"] is False
    outlook = (await client.get("/api/reports/outlook")).json()
    assert outlook["members"] == 1 and outlook["members_monthly_minor"] == 2000000
    # A service only for members.
    await client.patch(f"/api/services/{setup['service']['id']}", json={"members_only": True})
    other = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 10),
            "customer": customer(full_name="Otra", phone="+54 9 11 4444-0000"),
        },
    )
    assert other.status_code == 403, other.text
    assert other.json()["detail"] == "plan_only"
    await client.post(f"/api/memberships/{mid}/end")
    assert (await client.get("/api/memberships")).json() == []
    # Given at the counter, the first month is recorded as paid.
    customer_id = memberships[0]["customer_id"]
    given = await client.post(
        "/api/memberships",
        json={"customer_id": customer_id, "plan_id": plan.json()["id"], "method": "cash"},
    )
    assert given.status_code == 201
    assert (await client.get("/api/other-income")).json()[0]["kind"] == "membership"


async def test_supplies_files_formulas(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    product = await client.post(
        "/api/products",
        json={
            "name": "Tintura",
            "price_minor": 500000,
            "cost_minor": 100000,
            "stock": 5,
            "supplier": "Distri",
            "supplier_phone": "+5411",
        },
    )
    pid = product.json()["id"]
    await client.patch(f"/api/products/{pid}", json={"low_stock_at": 4})
    sid = setup["service"]["id"]
    put = await client.put(
        f"/api/services/{sid}/supplies", json={"items": [{"product_id": pid, "quantity": 2}]}
    )
    assert put.json()[0]["cost_minor"] == 200000
    margin = (await client.get("/api/reports/margins")).json()[0]
    assert margin["margin_minor"] == 1000000 - 200000
    made = await book(other_client, setup, at(datetime.now(TZ).date() + timedelta(days=1), 9))
    assert made
    found = await client.get(
        "/api/bookings",
        params={
            "from": datetime.now(TZ).isoformat(),
            "to": (datetime.now(TZ) + timedelta(days=5)).isoformat(),
        },
    )
    bid = found.json()[0]["id"]
    await client.post(f"/api/bookings/{bid}/status", json={"status": "completed"})
    products = (await client.get("/api/products")).json()
    assert products[0]["stock"] == 3
    shopping = (await client.get("/api/products/shopping-list")).json()
    assert shopping[0]["suggested"] == 5 and shopping[0]["supplier_phone"] == "+5411"
    messages = (await client.get("/api/staff-messages")).json()
    assert any(m["kind"] == "low_stock" for m in messages)
    cid = found.json()[0]["customer"]["id"]
    formula = await client.post(f"/api/customers/{cid}/formulas", json={"text": "7.1 + 20 vol"})
    assert formula.status_code == 201
    file = await client.post(
        f"/api/customers/{cid}/files",
        json={"name": "antes.png", "content_type": "image/png", "data": PNG},
    )
    assert file.status_code == 201, file.text
    bad = await client.post(
        f"/api/customers/{cid}/files",
        json={"name": "x.pdf", "content_type": "application/pdf", "data": PNG},
    )
    assert bad.status_code == 422
    club = (await client.get(f"/api/customers/{cid}/club")).json()
    assert club["formulas"][0]["text"] == "7.1 + 20 vol" and club["files"][0]["name"] == "antes.png"
    got = await client.get(f"/api/customer-files/{file.json()['id']}")
    assert got.headers["content-type"] == "image/png"


async def test_links_and_customer_link(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    link = await client.post("/api/links", json={"label": "Para Marta"})
    code = link.json()["code"]
    info = (await other_client.get(f"/api/public/links/{code}")).json()
    assert info["used"] is False and info["business_slug"] == setup["slug"]
    day = a_week_ahead()
    made = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 9),
            "customer": customer(),
            "link_code": code,
            "access_need": "Rampa",
        },
    )
    assert made.status_code == 201, made.text
    assert made.json()["access_need"] == "Rampa"
    again = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 11),
            "customer": customer(),
            "link_code": code,
        },
    )
    assert again.status_code == 409 and again.json()["detail"] == "link_used"
    token = made.json()["manage_token"]
    way = await other_client.post(f"/api/public/bookings/{token}/on-the-way")
    assert way.json()["on_the_way_at"] is not None
    contact = await other_client.post(
        f"/api/public/bookings/{token}/contact", json={"contact_preference": "email"}
    )
    assert contact.json()["contact_preference"] == "email"
    data = (await other_client.get(f"/api/public/bookings/{token}/my-data")).json()
    assert data["full_name"] == "Ana Gómez" and len(data["bookings"]) == 1
    await client.patch(
        f"/api/services/{setup['service']['id']}", json={"prepare_text": "Traé el pelo seco"}
    )
    view = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert view["prepare_text"] == "Traé el pelo seco"
    popular = (
        await other_client.get(f"/api/public/businesses/{setup['slug']}/popular-times")
    ).json()
    assert popular[0]["hours"] == [9]
    nxt = await other_client.get(
        f"/api/public/businesses/{setup['slug']}/soonest-by-pro",
        params={"service_id": setup["service"]["id"]},
    )
    assert nxt.json()[0]["starts_at"] is not None


async def test_owner_reports(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free_setup(client)
    await book(other_client, setup, at(a_week_ahead(), 9))
    for path in (
        "/api/reports/at-risk",
        "/api/reports/no-shows",
        "/api/reports/no-shows?by=hour",
        "/api/reports/by-hour",
        "/api/reports/low-demand",
        "/api/reports/free-hours",
        "/api/reports/team-pay",
        "/api/reports/outlook",
        "/api/reports/supplies-used",
        "/api/cash/tips-split",
    ):
        response = await client.get(path)
        assert response.status_code == 200, (path, response.text)
    hours = (await client.get("/api/reports/free-hours")).json()
    day = a_week_ahead()
    row = next(r for r in hours if r["weekday"] == day.weekday())
    assert row["booked_hours"] >= 1
    outlook = (await client.get("/api/reports/outlook")).json()
    assert outlook["to_break_even_minor"] == outlook["expenses_minor"]
    slots = await client.get(
        "/api/club/find-slots", params={"service_id": setup["service"]["id"], "count": 3}
    )
    assert len(slots.json()) == 3
    await client.patch(f"/api/resources/{setup['resource_id']}", json={"hourly_rate_minor": 500000})
    pay = (await client.get("/api/reports/team-pay")).json()
    assert pay[0]["name"] == "Rosa"
    await client.patch("/api/business", json={"daily_summary": True})
    messages = (await client.get("/api/staff-messages")).json()
    assert any(m["kind"] == "daily_summary" for m in messages)
    # Asking twice writes it once.
    again = (await client.get("/api/staff-messages")).json()
    assert sum(1 for m in again if m["kind"] == "daily_summary") == 1
    sent = await client.post(
        "/api/club/notify-resource", json={"resource_id": setup["resource_id"], "body": "Demora"}
    )
    assert sent.status_code == 422


async def test_close_rest_of_day_and_tip_split(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await free_setup(client)
    second = (await client.post("/api/resources", json={"name": "Juan"})).json()["id"]
    closed = await client.post("/api/club/close-rest", json={"reason": "Corte de luz"})
    assert closed.status_code == 200
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    assert made
    found = await client.get(
        "/api/bookings",
        params={
            "from": datetime.now(TZ).isoformat(),
            "to": (datetime.now(TZ) + timedelta(days=10)).isoformat(),
        },
    )
    bid = found.json()[0]["id"]
    paid = await client.post(
        f"/api/bookings/{bid}/counter-payments",
        json={
            "method": "cash",
            "amount_minor": 100,
            "tip_minor": 1000,
            "tip_split_resource_id": second,
        },
    )
    assert paid.status_code == 201, paid.text
    tips = {t["name"]: t["amount_minor"] for t in (await client.get("/api/cash/tips-split")).json()}
    assert tips == {"Rosa": 500, "Juan": 500}
    bad = await client.post(
        f"/api/bookings/{bid}/counter-payments",
        json={
            "method": "cash",
            "amount_minor": 100,
            "tip_minor": 10,
            "tip_split_resource_id": setup["resource_id"],
        },
    )
    assert bad.status_code == 422
