from datetime import datetime

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, book, customer, set_up_business


async def test_the_cash_count_shows_what_should_be_in_the_drawer(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 10))
    booking_id = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()[0]["id"]
    await client.post(
        f"/api/bookings/{booking_id}/counter-payments",
        json={"method": "cash", "amount_minor": 800_000, "tip_minor": 50_000},
    )
    await client.post(
        f"/api/bookings/{booking_id}/counter-payments",
        json={"method": "card", "amount_minor": 200_000},
    )
    today = datetime.now(TZ).date()
    await client.post(
        "/api/expenses",
        json={"day": str(today), "category": "Insumos", "amount_minor": 100_000},
    )
    await client.post(
        "/api/expenses",
        json={
            "day": str(today),
            "category": "Alquiler",
            "amount_minor": 900_000,
            "method": "transfer",
        },
    )
    before = (await client.get("/api/cash/count")).json()
    assert before["cash_in_minor"] == 850_000
    assert before["cash_out_minor"] == 100_000
    assert before["expected_minor"] == 750_000
    assert before["counted_minor"] is None
    assert before["difference_minor"] is None
    saved = await client.put(
        "/api/cash/count",
        json={"opening_minor": 200_000, "counted_minor": 940_000, "note": "Faltan 100"},
    )
    assert saved.status_code == 200, saved.text
    closed = saved.json()
    assert closed["expected_minor"] == 950_000
    assert closed["counted_minor"] == 940_000
    assert closed["difference_minor"] == -10_000
    assert closed["note"] == "Faltan 100"
    again = (
        await client.put(
            "/api/cash/count", json={"opening_minor": 200_000, "counted_minor": 950_000}
        )
    ).json()
    assert again["difference_minor"] == 0
    other_day = (await client.get("/api/cash/count", params={"day": str(day)})).json()
    assert other_day["counted_minor"] is None


async def test_quick_replies_are_saved_with_the_business(client: AsyncClient) -> None:
    await set_up_business(client)
    saved = await client.patch(
        "/api/business",
        json={
            "quick_replies": ["  Hola {nombre}, te esperamos el {dia} a las {hora}. ", "Gracias!"]
        },
    )
    assert saved.status_code == 200, saved.text
    assert saved.json()["quick_replies"] == [
        "Hola {nombre}, te esperamos el {dia} a las {hora}.",
        "Gracias!",
    ]
    too_many = await client.patch("/api/business", json={"quick_replies": ["Hola"] * 11})
    assert too_many.status_code == 422


async def test_a_professional_s_day_moves_to_another_who_is_free(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    julian = (
        await client.post("/api/resources", json={"name": "Julián", "kind": "Profesional"})
    ).json()
    await client.patch(
        f"/api/services/{setup['service']['id']}",
        json={"resource_ids": [setup["resource_id"], julian["id"]]},
    )
    day = a_week_ahead()
    for hour in (9, 10, 11):
        await other_client.post(
            f"/api/public/businesses/{setup['slug']}/bookings",
            json={
                "service_id": setup["service"]["id"],
                "resource_id": setup["resource_id"],
                "starts_at": at(day, hour),
                "customer": customer(phone=f"+54 9 11 5555-000{hour - 8}"),
            },
        )
    # Julián already has 10:00 taken, so that one stays with Rosa.
    await client.post(
        "/api/bookings",
        json={
            "service_id": setup["service"]["id"],
            "resource_id": julian["id"],
            "starts_at": at(day, 10),
            "customer": customer(full_name="Luis Díaz", phone="+54 9 11 5555-1111"),
        },
    )
    same = await client.post(
        f"/api/days/{day}/reassign",
        json={"from_resource_id": setup["resource_id"], "to_resource_id": setup["resource_id"]},
    )
    assert same.status_code == 422
    moved = await client.post(
        f"/api/days/{day}/reassign",
        json={"from_resource_id": setup["resource_id"], "to_resource_id": julian["id"]},
    )
    assert moved.status_code == 200, moved.text
    assert moved.json() == {"moved": 2, "kept": 1}
    agenda = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    rosa = [
        datetime.fromisoformat(b["starts_at"]).astimezone(TZ).hour
        for b in agenda
        if b["resource"]["id"] == setup["resource_id"]
    ]
    assert rosa == [10]
    notices = [n for n in (await client.get("/api/notifications")).json() if n["kind"] == "notice"]
    assert len(notices) == 2
    assert all("Julián" in n["body"] for n in notices)
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert (report["online_bookings"], report["panel_bookings"]) == (3, 1)


async def test_two_records_of_the_same_customer_are_joined(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 11),
            "customer": customer(full_name="ana gomez", phone="1155550000"),
        },
    )
    customers = (await client.get("/api/customers")).json()
    assert len(customers) == 2
    pairs = (await client.get("/api/customers/duplicates")).json()
    assert len(pairs) == 1
    assert {pairs[0]["keep_id"], pairs[0]["other_id"]} == {c["id"] for c in customers}
    other = next(c for c in customers if c["phone"] == "1155550000")
    keep = next(c for c in customers if c["id"] != other["id"])
    await client.patch(f"/api/customers/{other['id']}", json={"tags": ["vip"], "notes": "Alérgica"})
    joined = await client.post(f"/api/customers/{other['id']}/merge", json={"into_id": keep["id"]})
    assert joined.status_code == 200, joined.text
    body = joined.json()
    assert body["bookings"] == 2
    assert body["tags"] == ["vip"]
    assert "Alérgica" in body["notes"]
    assert len((await client.get("/api/customers")).json()) == 1
    assert (await client.get("/api/customers/duplicates")).json() == []
    gone = await client.post(f"/api/customers/{other['id']}/merge", json={"into_id": keep["id"]})
    assert gone.status_code == 404
