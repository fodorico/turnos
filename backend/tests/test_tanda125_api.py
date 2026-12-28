"""Tanda 125: combos of services and price raises scheduled for a day."""

from datetime import date, timedelta

from httpx import AsyncClient
from sqlalchemy import text
from sqlalchemy.ext.asyncio import AsyncEngine

from tests.helpers import a_week_ahead, at
from tests.test_tanda122_api import body, free


async def test_a_combo_adds_up_its_services(client: AsyncClient) -> None:
    setup = await free(client)
    first = setup["service"]
    second = await client.post(
        "/api/services",
        json={
            "name": "Barba",
            "duration_minutes": 30,
            "price_minor": 500000,
            "deposit_kind": "none",
            "deposit_value": 0,
            "resource_ids": first["resource_ids"],
        },
    )
    assert second.status_code == 201, second.text
    same = await client.post(
        "/api/services/combo", json={"service_ids": [first["id"], first["id"]]}
    )
    assert same.json()["detail"] == "same_service"
    combo = await client.post(
        "/api/services/combo",
        json={"service_ids": [first["id"], second.json()["id"]], "discount_percent": 10},
    )
    assert combo.status_code == 201, combo.text
    made = combo.json()
    total = first["price_minor"] + 500000
    assert made["name"] == f"{first['name']} + Barba"
    assert made["duration_minutes"] == first["duration_minutes"] + 30
    assert made["price_minor"] == round(total * 0.9 / 100) * 100
    assert made["was_price_minor"] == total
    assert made["resource_ids"] == first["resource_ids"]
    loner = await client.post("/api/resources", json={"name": "Otra", "kind": "Cancha"})
    third = await client.post(
        "/api/services",
        json={
            "name": "Solo",
            "duration_minutes": 30,
            "price_minor": 100000,
            "deposit_kind": "none",
            "deposit_value": 0,
            "resource_ids": [loner.json()["id"]],
        },
    )
    apart = await client.post(
        "/api/services/combo", json={"service_ids": [first["id"], third.json()["id"]]}
    )
    assert apart.json()["detail"] == "no_common_resource"


async def test_a_scheduled_raise_applies_on_its_day(
    client: AsyncClient, other_client: AsyncClient, engine: AsyncEngine
) -> None:
    setup = await free(client)
    price = setup["service"]["price_minor"]
    past = await client.post(
        "/api/price-schedules", json={"percent": 10, "apply_on": date.today().isoformat()}
    )
    assert past.json()["detail"] == "past_date"
    soon = (date.today() + timedelta(days=2)).isoformat()
    made = await client.post(
        "/api/price-schedules", json={"percent": 10, "round_to": 100, "apply_on": soon}
    )
    assert made.status_code == 201, made.text
    services = (await client.get("/api/services")).json()
    assert services[0]["price_minor"] == price
    other = await client.post("/api/price-schedules", json={"percent": 50, "apply_on": soon})
    gone = await client.delete(f"/api/price-schedules/{other.json()['id']}")
    assert gone.status_code == 204
    # A raise whose day came applies the next time the prices are read, once.
    async with engine.begin() as conn:
        await conn.execute(text("update price_schedules set apply_on = current_date - 1"))
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    raised = round(price * 1.1 / 10000) * 10000
    assert page["services"][0]["price_minor"] == raised
    assert (await client.get("/api/services")).json()[0]["price_minor"] == raised
    schedules = (await client.get("/api/price-schedules")).json()
    assert schedules[0]["applied_at"] is not None
    late = await client.delete(f"/api/price-schedules/{schedules[0]['id']}")
    assert late.json()["detail"] == "already_applied"


async def test_the_portal_keeps_the_contact_preference(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await free(client)
    await client.patch("/api/business", json={"customer_portal": True})
    url = f"/api/public/businesses/{setup['slug']}/portal"
    phone = "+54 9 11 5555-0000"
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings", json=body(setup, at(a_week_ahead(), 9))
    )
    asked = (await other_client.post(f"{url}/code", json={"phone": phone})).json()
    entered = await other_client.post(
        f"{url}/enter", json={"phone": phone, "code": asked["demo_code"]}
    )
    assert entered.status_code == 200, entered.text
    token = entered.json()["token"]
    headers = {"Authorization": f"Bearer {token}"}
    wrong = await other_client.patch(url, json={"contact_preference": "call"}, headers=headers)
    assert wrong.status_code == 422
    saved = await other_client.patch(url, json={"contact_preference": "llamada"}, headers=headers)
    assert saved.status_code == 200, saved.text
    assert saved.json()["contact_preference"] == "llamada"
