from datetime import datetime

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


def times(values: list[str]) -> list[datetime]:
    return [datetime.fromisoformat(value) for value in values]


def t(value: str) -> datetime:
    return datetime.fromisoformat(value)


async def test_an_extra_adds_price_and_time(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    service_id = setup["service"]["id"]
    wash = await client.post(
        f"/api/services/{service_id}/extras",
        json={"name": "Lavado", "price_minor": 200_000, "minutes": 30},
    )
    assert wash.status_code == 201, wash.text
    page = (await client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["extras"] == [
        {"id": wash.json()["id"], "name": "Lavado", "price_minor": 200_000, "minutes": 30}
    ]
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}"
    plain = (
        await client.get(f"{url}/availability", params={"service_id": service_id, "day": str(day)})
    ).json()
    longer = (
        await client.get(
            f"{url}/availability",
            params={"service_id": service_id, "day": str(day), "extra_ids": wash.json()["id"]},
        )
    ).json()
    # Open 9 to 13: an hour and a half can't start at 12 any more.
    assert t(at(day, 12)) in times([s["starts_at"] for s in plain["slots"]])
    assert t(at(day, 12)) not in times([s["starts_at"] for s in longer["slots"]])
    assert longer["slots"][0]["price_minor"] == 1_000_000
    quote = (
        await client.post(
            f"{url}/quote", json={"service_id": service_id, "extra_ids": [wash.json()["id"]]}
        )
    ).json()
    assert quote["price_minor"] == 1_200_000
    assert quote["extras_minor"] == 200_000
    assert quote["deposit_minor"] == 360_000
    assert quote["extra_minutes"] == 30
    booked = await client.post(
        f"{url}/bookings",
        json={
            "service_id": service_id,
            "starts_at": at(day, 10),
            "customer": customer(),
            "extra_ids": [wash.json()["id"]],
        },
    )
    assert booked.status_code == 201, booked.text
    body = booked.json()
    assert body["price_minor"] == 1_200_000
    assert body["extras"] == [{"name": "Lavado", "price_minor": 200_000, "minutes": 30}]
    assert t(body["ends_at"]) == t(at(day, 11, 30))
    # The time after it stays free from 11:30.
    after = (
        await client.get(f"{url}/availability", params={"service_id": service_id, "day": str(day)})
    ).json()
    starts = times([s["starts_at"] for s in after["slots"]])
    assert t(at(day, 11)) not in starts and t(at(day, 11, 30)) in starts
    # A turned-off extra can't be booked.
    await client.patch(f"/api/extras/{wash.json()['id']}", json={"is_active": False})
    off = await client.post(
        f"{url}/quote", json={"service_id": service_id, "extra_ids": [wash.json()["id"]]}
    )
    assert off.status_code == 422
    assert off.json()["detail"] == "invalid_extra"


async def test_a_price_rule_changes_the_price_at_its_times(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    service_id = setup["service"]["id"]
    day = a_week_ahead()
    rule = await client.post(
        "/api/price-rules",
        json={
            "name": "Mañanas",
            "weekdays": [day.weekday()],
            "starts": "09:00",
            "ends": "11:00",
            "percent": -20,
        },
    )
    assert rule.status_code == 201, rule.text
    url = f"/api/public/businesses/{setup['slug']}"
    page = (await client.get(url)).json()
    assert page["services"][0]["has_price_rules"] is True
    slots = (
        await client.get(f"{url}/availability", params={"service_id": service_id, "day": str(day)})
    ).json()["slots"]
    prices = {t(s["starts_at"]): (s["price_minor"], s["rule_name"]) for s in slots}
    assert prices[t(at(day, 9))] == (800_000, "Mañanas")
    assert prices[t(at(day, 11))] == (1_000_000, "")
    quote = (
        await client.post(f"{url}/quote", json={"service_id": service_id, "starts_at": at(day, 10)})
    ).json()
    assert quote["price_minor"] == 800_000
    assert quote["adjustment_minor"] == -200_000
    assert quote["rule_name"] == "Mañanas"
    booked = await client.post(
        f"{url}/bookings",
        json={"service_id": service_id, "starts_at": at(day, 10), "customer": customer()},
    )
    assert booked.json()["price_minor"] == 800_000
    assert booked.json()["deposit_minor"] == 240_000
    # A rule for the service comes first; turning it off brings the business-wide one back.
    own = (
        await client.post(
            "/api/price-rules",
            json={
                "name": "Corte temprano",
                "service_id": service_id,
                "weekdays": [day.weekday()],
                "starts": "09:00",
                "ends": "10:00",
                "percent": 10,
            },
        )
    ).json()
    early = (
        await client.post(f"{url}/quote", json={"service_id": service_id, "starts_at": at(day, 9)})
    ).json()
    assert early["price_minor"] == 1_100_000
    await client.patch(f"/api/price-rules/{own['id']}", json={"is_active": False})
    early = (
        await client.post(f"{url}/quote", json={"service_id": service_id, "starts_at": at(day, 9)})
    ).json()
    assert early["price_minor"] == 800_000
    bad = await client.post(
        "/api/price-rules",
        json={"name": "X", "weekdays": [0], "starts": "10:00", "ends": "09:00", "percent": 5},
    )
    assert bad.status_code == 422


async def test_the_panel_books_with_extras_and_a_class_takes_no_extra_time(
    client: AsyncClient,
) -> None:
    setup = await set_up_business(client)
    service_id = setup["service"]["id"]
    color = (
        await client.post(
            f"/api/services/{service_id}/extras",
            json={"name": "Color", "price_minor": 500_000, "minutes": 60},
        )
    ).json()
    day = a_week_ahead()
    created = await client.post(
        "/api/bookings",
        json={
            "service_id": service_id,
            "resource_id": setup["resource_id"],
            "starts_at": at(day, 9),
            "customer": customer(),
            "extra_ids": [color["id"]],
        },
    )
    assert created.status_code == 201, created.text
    assert created.json()["price_minor"] == 1_500_000
    assert t(created.json()["ends_at"]) == t(at(day, 11))
    assert created.json()["extras"][0]["name"] == "Color"
    workshop = (
        await client.post(
            "/api/services",
            json={
                "name": "Taller",
                "duration_minutes": 60,
                "price_minor": 100_000,
                "capacity": 5,
                "resource_ids": [setup["resource_id"]],
            },
        )
    ).json()
    long = await client.post(
        f"/api/services/{workshop['id']}/extras",
        json={"name": "Hora extra", "price_minor": 1, "minutes": 60},
    )
    assert long.status_code == 422
    assert long.json()["detail"] == "extra_time_class"
    kit = await client.post(
        f"/api/services/{workshop['id']}/extras",
        json={"name": "Kit de materiales", "price_minor": 50_000},
    )
    assert kit.status_code == 201
