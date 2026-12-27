from datetime import time

from httpx import AsyncClient

from app.api.public import opening_hours
from app.models import WorkingHours
from tests.helpers import set_up_business


def test_hours_that_overlap_or_touch_are_joined() -> None:
    hours = [
        WorkingHours(weekday=0, starts=time(9), ends=time(13)),
        WorkingHours(weekday=0, starts=time(15), ends=time(19)),
        WorkingHours(weekday=0, starts=time(12), ends=time(14)),
        WorkingHours(weekday=1, starts=time(10), ends=time(12)),
        WorkingHours(weekday=1, starts=time(12), ends=time(18)),
    ]
    joined = [(h.weekday, h.starts, h.ends) for h in opening_hours(hours)]
    assert joined == [
        (0, time(9), time(14)),
        (0, time(15), time(19)),
        (1, time(10), time(18)),
    ]


async def test_the_booking_page_says_when_the_business_attends(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    resource_id = setup["service"]["resource_ids"][0]
    await client.put(
        f"/api/resources/{resource_id}/hours",
        json={
            "hours": [
                {"weekday": 2, "starts": "09:00", "ends": "13:00"},
                {"weekday": 2, "starts": "16:00", "ends": "20:00"},
            ]
        },
    )
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["opening_hours"] == [
        {"weekday": 2, "starts": "09:00:00", "ends": "13:00:00"},
        {"weekday": 2, "starts": "16:00:00", "ends": "20:00:00"},
    ]
    # A professional who gives no listed service doesn't count.
    other = (await client.post("/api/resources", json={"name": "Julián"})).json()
    await client.put(
        f"/api/resources/{other['id']}/hours",
        json={"hours": [{"weekday": 5, "starts": "09:00", "ends": "12:00"}]},
    )
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert [h["weekday"] for h in page["opening_hours"]] == [2, 2]
