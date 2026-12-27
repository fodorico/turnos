from datetime import datetime, time, timedelta
from zoneinfo import ZoneInfo

from httpx import AsyncClient

from app.bookings import window
from app.models import Business
from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_prices_go_up_by_a_percent_rounded(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    await client.patch(f"/api/services/{setup['service']['id']}", json={"category": "Cortes"})
    other = (
        await client.post(
            "/api/services",
            json={
                "name": "Color",
                "duration_minutes": 60,
                "price_minor": 1_234_500,
                "deposit_kind": "none",
                "deposit_value": 0,
                "resource_ids": [setup["resource_id"]],
            },
        )
    ).json()
    own = await client.put(
        f"/api/services/{setup['service']['id']}/resource-prices",
        json={"prices": [{"resource_id": setup["resource_id"], "price_minor": 1_100_000}]},
    )
    assert own.status_code == 200, own.text
    raised = await client.post(
        "/api/services/prices", json={"percent": 12.5, "category": "Cortes", "round_to": 100}
    )
    assert raised.status_code == 200, raised.text
    assert raised.json() == {"services": 1, "professional_prices": 1}
    services = {s["id"]: s for s in (await client.get("/api/services")).json()}
    assert services[setup["service"]["id"]]["price_minor"] == 1_130_000
    assert services[other["id"]]["price_minor"] == 1_234_500
    prices = (await client.get(f"/api/services/{setup['service']['id']}/resource-prices")).json()
    assert prices == [{"resource_id": setup["resource_id"], "price_minor": 1_240_000}]
    everything = (await client.post("/api/services/prices", json={"percent": 10})).json()
    assert everything["services"] == 2
    services = {s["id"]: s for s in (await client.get("/api/services")).json()}
    assert services[other["id"]]["price_minor"] == 1_358_000


async def test_a_second_reminder_and_the_business_s_own_words(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    saved = await client.patch(
        "/api/business",
        json={
            "second_reminder_hours": 2,
            "booked_message": "Traé la ropa cómoda.",
            "privacy_policy": "Usamos tu teléfono solo para tu turno.",
        },
    )
    assert saved.status_code == 200, saved.text
    await book(other_client, setup, at(a_week_ahead(), 10))
    messages = (await client.get("/api/notifications")).json()
    assert len([m for m in messages if m["kind"] == "reminder"]) == 2
    booked = next(m for m in messages if m["kind"] == "booked")
    assert "Traé la ropa cómoda." in booked["body"]
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["privacy_policy"] == "Usamos tu teléfono solo para tu turno."


def test_same_day_bookings_close_at_the_business_s_time() -> None:
    business = Business(
        timezone="America/Argentina/Buenos_Aires",
        min_notice_minutes=60,
        max_days_ahead=30,
        same_day_until=time(12),
    )
    tz = ZoneInfo(business.timezone)
    morning = datetime(2027, 3, 10, 9, 0, tzinfo=tz)
    assert window(business, morning).earliest == morning + timedelta(hours=1)
    afternoon = datetime(2027, 3, 10, 13, 0, tzinfo=tz)
    assert window(business, afternoon).earliest == datetime(2027, 3, 11, 0, 0, tzinfo=tz)
    business.same_day_until = None
    assert window(business, afternoon).earliest == afternoon + timedelta(hours=1)


async def test_offer_price_reminder_words_and_new_customers_by_month(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    price = setup["service"]["price_minor"]
    saved = await client.patch(
        f"/api/services/{setup['service']['id']}", json={"was_price_minor": price + 500_000}
    )
    assert saved.json()["was_price_minor"] == price + 500_000
    await client.patch(
        "/api/business",
        json={"reminder_message": "Hay estacionamiento enfrente.", "same_day_until": "18:30:00"},
    )
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["was_price_minor"] == price + 500_000
    await book(other_client, setup, at(a_week_ahead(), 10))
    reminders = [
        m for m in (await client.get("/api/notifications")).json() if m["kind"] == "reminder"
    ]
    assert reminders and "Hay estacionamiento enfrente." in reminders[0]["body"]
    business = (await client.get("/api/business")).json()
    assert business["same_day_until"] == "18:30:00"
    cleared = await client.patch("/api/business", json={"same_day_until": None})
    assert cleared.json()["same_day_until"] is None
    year = datetime.now(ZoneInfo("America/Argentina/Buenos_Aires")).year
    report = (await client.get(f"/api/reports/year?year={year}")).json()
    assert sum(month["new_customers"] for month in report["months"]) >= 1
    await client.patch(f"/api/services/{setup['service']['id']}", json={"was_price_minor": 0})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["was_price_minor"] == 0


async def test_a_professional_s_daily_limit_closes_their_day_online(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    limited = await client.patch(f"/api/resources/{setup['resource_id']}", json={"daily_limit": 1})
    assert limited.json()["daily_limit"] == 1
    day = a_week_ahead()
    await book(other_client, setup, at(day, 10))
    url = f"/api/public/businesses/{setup['slug']}/availability"
    params = {"service_id": setup["service"]["id"], "day": day.isoformat()}
    assert (await other_client.get(url, params=params)).json()["slots"] == []
    again = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 12),
            "customer": customer(phone="+5491100000077"),
        },
    )
    assert again.status_code == 422, again.text
    await client.patch(f"/api/resources/{setup['resource_id']}", json={"daily_limit": 0})
    assert (await other_client.get(url, params=params)).json()["slots"] != []
