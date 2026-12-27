from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_fixed_expenses_are_copied_to_the_next_month(client: AsyncClient) -> None:
    await set_up_business(client)
    for day, category, amount, fixed in (
        ("2027-01-31", "Alquiler", 900_000, True),
        ("2027-01-10", "Internet", 50_000, True),
        ("2027-01-12", "Insumos", 20_000, False),
    ):
        made = await client.post(
            "/api/expenses",
            json={"day": day, "category": category, "amount_minor": amount, "fixed": fixed},
        )
        assert made.status_code == 201, made.text
    copied = (await client.post("/api/expenses/copy-fixed", json={"month": "2027-02-15"})).json()
    assert copied == {"copied": 2, "skipped": 0}
    february = (
        await client.get("/api/expenses", params={"from": "2027-02-01", "to": "2027-02-28"})
    ).json()
    assert sorted((e["day"], e["category"], e["fixed"]) for e in february) == [
        ("2027-02-10", "Internet", True),
        ("2027-02-28", "Alquiler", True),
    ]
    again = (await client.post("/api/expenses/copy-fixed", json={"month": "2027-02-01"})).json()
    assert again == {"copied": 0, "skipped": 2}


async def test_services_follow_the_owner_s_order_and_show_new_and_popular(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    second = (
        await client.post(
            "/api/services",
            json={
                "name": "Color",
                "duration_minutes": 60,
                "price_minor": 2_000_000,
                "deposit_kind": "none",
                "deposit_value": 0,
                "resource_ids": [setup["resource_id"]],
            },
        )
    ).json()
    ordered = await client.put(
        "/api/services/order", json={"ids": [second["id"], setup["service"]["id"]]}
    )
    assert ordered.status_code == 200, ordered.text
    assert [s["name"] for s in (await client.get("/api/services")).json()] == ["Color", "Corte"]
    bad = await client.put("/api/services/order", json={"ids": [second["id"]]})
    assert bad.status_code == 422
    day = a_week_ahead()
    for hour in (9, 10, 11):
        await other_client.post(
            f"/api/public/businesses/{setup['slug']}/bookings",
            json={
                "service_id": setup["service"]["id"],
                "starts_at": at(day, hour),
                "customer": customer(phone=f"+54 9 11 5555-000{hour - 8}"),
            },
        )
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert [s["name"] for s in page["services"]] == ["Color", "Corte"]
    corte = next(s for s in page["services"] if s["name"] == "Corte")
    color = next(s for s in page["services"] if s["name"] == "Color")
    assert corte["popular"] is True and color["popular"] is False
    assert color["is_new"] is True
