from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_the_report_compares_with_the_days_before(client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()

    async def booking(starts_at: str, status: str | None) -> None:
        created = await client.post(
            "/api/bookings",
            json={
                "service_id": setup["service"]["id"],
                "resource_id": setup["resource_id"],
                "starts_at": starts_at,
                "customer": customer(),
            },
        )
        assert created.status_code == 201, created.text
        if status:
            await client.post(
                f"/api/bookings/{created.json()['id']}/status", json={"status": status}
            )

    # Two days in the report, and the two days right before.
    await booking(at(day, 9), "completed")
    await booking(at(day - timedelta(days=1), 9), "completed")
    await booking(at(day - timedelta(days=2), 10), "completed")
    await booking(at(day - timedelta(days=2), 11), "cancelled")
    await booking(at(day - timedelta(days=3), 9), None)
    report = (
        await client.get(
            "/api/reports",
            params={"from": day.isoformat(), "to": (day + timedelta(days=1)).isoformat()},
        )
    ).json()
    assert report["bookings"] == 1
    previous = report["previous"]
    assert previous["from_day"] == (day - timedelta(days=2)).isoformat()
    assert previous["to_day"] == (day - timedelta(days=1)).isoformat()
    assert previous["bookings"] == 3
    assert previous["completed"] == 2
    assert previous["cancelled"] == 1
    assert previous["revenue_minor"] == 2_000_000
