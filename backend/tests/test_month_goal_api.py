from datetime import date, timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_the_report_shows_the_month_against_its_goal(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    [item] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(f"/api/bookings/{item['id']}/status", json={"status": "completed"})
    params = {"from": day.isoformat(), "to": day.isoformat()}
    assert (await client.get("/api/reports", params=params)).json()["month_goal"] is None
    saved = await client.patch("/api/business", json={"monthly_goal_minor": 50_000_00})
    assert saved.json()["monthly_goal_minor"] == 50_000_00
    goal = (await client.get("/api/reports", params=params)).json()["month_goal"]
    assert goal == {
        "month": day.replace(day=1).isoformat(),
        "goal_minor": 50_000_00,
        "revenue_minor": item["price_minor"],
    }
    # The month is the last day's: another month has nothing attended yet.
    later: date = (day.replace(day=1) + timedelta(days=40)).replace(day=1)
    other = await client.get(
        "/api/reports", params={"from": later.isoformat(), "to": later.isoformat()}
    )
    assert other.json()["month_goal"]["revenue_minor"] == 0
    refused = await client.patch("/api/business", json={"monthly_goal_minor": -1})
    assert refused.status_code == 422
