from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_hidden_address_gift_card_services_and_reminder(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        "/api/business",
        json={"address": "Av. Siempreviva 742", "hide_address": True, "cancel_until_hours": 2},
    )
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["address"] == "" and page["address_after_booking"] is True
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    assert made["business_address"] == "Av. Siempreviva 742"
    outbox = (await client.get("/api/notifications")).json()
    reminder = next(item for item in outbox if item["kind"] == "reminder")
    assert f"Tu código: {made['code']}." in reminder["body"]
    assert "Podés cancelarlo o cambiarlo hasta el" in reminder["body"]
    other = (
        await client.post(
            "/api/services",
            json={
                "name": "Color",
                "duration_minutes": 60,
                "price_minor": 500_000,
                "deposit_kind": "percent",
                "deposit_value": 50,
                "resource_ids": [setup["resource_id"]],
            },
        )
    ).json()
    card = (
        await client.post(
            "/api/gift-cards", json={"amount_minor": 500_000, "service_ids": [other["id"]]}
        )
    ).json()
    assert card["service_ids"] == [other["id"]]
    wrong = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead() + timedelta(days=1), 9),
            "customer": customer(),
            "gift_card_code": card["code"],
        },
    )
    assert wrong.status_code == 422 and wrong.json()["detail"] == "gift_card_service"


async def test_weekday_revenue_and_new_customers_per_service(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    made = await book(other_client, setup, at(day, 9))
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["weekday_revenue"][day.weekday()] == 1_000_000
    assert sum(report["weekday_revenue"]) == 1_000_000
    assert report["services"][0]["new_customers"] == 1
