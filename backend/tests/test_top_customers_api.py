from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_the_report_lists_the_best_customers(client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()

    async def done(starts_at: str, who: dict[str, str]) -> int:
        created = await client.post(
            "/api/bookings",
            json={
                "service_id": setup["service"]["id"],
                "resource_id": setup["resource_id"],
                "starts_at": starts_at,
                "customer": who,
            },
        )
        booking_id = int(created.json()["id"])
        marked = await client.post(
            f"/api/bookings/{booking_id}/status", json={"status": "completed"}
        )
        assert marked.status_code == 200, marked.text
        return booking_id

    ana = customer()
    bruno = customer(full_name="Bruno Díaz", phone="1155550123")
    await done(at(day, 9), ana)
    await done(at(day, 10), ana)
    await done(at(day, 11), bruno)
    # Booked but not attended: it doesn't count.
    await client.post(
        "/api/bookings",
        json={
            "service_id": setup["service"]["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(day, 12),
            "customer": bruno,
        },
    )
    report = (
        await client.get(
            "/api/reports",
            params={"from": day.isoformat(), "to": (day + timedelta(days=1)).isoformat()},
        )
    ).json()
    assert [(c["name"], c["visits"], c["spent_minor"]) for c in report["top_customers"]] == [
        ("Ana Gómez", 2, 2_000_000),
        ("Bruno Díaz", 1, 1_000_000),
    ]
