from datetime import datetime
from typing import Any

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, customer, set_up_business, sign_up


async def _times(client: AsyncClient, setup: dict[str, Any], day: str) -> list[str]:
    response = await client.get(
        f"/api/public/businesses/{setup['slug']}/availability",
        params={"service_id": setup["service"]["id"], "day": day},
    )
    assert response.status_code == 200, response.text
    return [
        f"{datetime.fromisoformat(slot['starts_at']).astimezone(TZ):%H:%M}"
        for slot in response.json()["slots"]
    ]


async def test_a_date_with_its_own_hours_replaces_the_weekly_ones(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead().isoformat()
    url = f"/api/resources/{setup['resource_id']}/special-days"
    assert (await _times(other_client, setup, day))[0] == "09:00"

    saved = await client.put(
        f"{url}/{day}",
        json={
            "hours": [{"starts": "18:00", "ends": "20:00"}, {"starts": "15:00", "ends": "16:00"}]
        },
    )
    assert saved.status_code == 200, saved.text
    assert saved.json() == [
        {
            "day": day,
            "hours": [
                {"starts": "15:00:00", "ends": "16:00:00"},
                {"starts": "18:00:00", "ends": "20:00:00"},
            ],
        }
    ]
    assert await _times(other_client, setup, day) == [
        "15:00",
        "18:00",
        "18:15",
        "18:30",
        "18:45",
        "19:00",
    ]
    booked = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead(), 18),
            "customer": customer(),
        },
    )
    assert booked.status_code == 201, booked.text
    morning = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead(), 9),
            "customer": customer(full_name="Bruno Díaz", phone="1155550002"),
        },
    )
    assert morning.status_code == 422

    # An empty list goes back to the weekly hours.
    assert (await client.put(f"{url}/{day}", json={"hours": []})).json() == []
    assert (await _times(other_client, setup, day))[0] == "09:00"


async def test_special_hours_are_checked_and_kept_to_the_business(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead().isoformat()
    url = f"/api/resources/{setup['resource_id']}/special-days/{day}"
    overlapping = await client.put(
        url,
        json={
            "hours": [{"starts": "10:00", "ends": "12:00"}, {"starts": "11:00", "ends": "13:00"}]
        },
    )
    assert overlapping.status_code == 422
    backwards = await client.put(url, json={"hours": [{"starts": "12:00", "ends": "10:00"}]})
    assert backwards.status_code == 422
    await sign_up(other_client, email="other@example.com")
    assert (await other_client.put(url, json={"hours": []})).status_code == 404
