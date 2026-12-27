from datetime import datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, set_up_business


async def next_free(client: AsyncClient, setup: dict[str, object], **params: object) -> Any:
    service = setup["service"]
    assert isinstance(service, dict)
    response = await client.get(
        f"/api/public/businesses/{setup['slug']}/next-free",
        params={"service_id": service["id"], **{k: str(v) for k, v in params.items()}},
    )
    assert response.status_code == 200, response.text
    return response.json()


async def test_it_finds_the_first_day_with_a_free_time(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    found = await next_free(other_client, setup, from_day=day)
    assert found["date"] == str(day)
    first = datetime.fromisoformat(found["slots"][0]["starts_at"])
    assert first == datetime.fromisoformat(at(day, 9))


async def test_a_closed_day_moves_it_to_the_next(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    closed = await client.post(
        "/api/business/closures",
        json={"starts_at": at(day, 0), "ends_at": at(day + timedelta(days=1), 0)},
    )
    assert closed.status_code == 201, closed.text
    found = await next_free(other_client, setup, from_day=day)
    assert found["date"] == str(day + timedelta(days=1))


async def test_past_the_last_day_there_is_none(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    await client.patch("/api/business", json={"max_days_ahead": 3})
    found = await next_free(other_client, setup, from_day=a_week_ahead())
    assert found == {"date": None, "slots": []}


async def test_each_day_says_how_many_times_are_free(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    closed = await client.post(
        "/api/business/closures",
        json={"starts_at": at(day, 0), "ends_at": at(day + timedelta(days=1), 0)},
    )
    assert closed.status_code == 201, closed.text
    service = setup["service"]
    response = await other_client.get(
        f"/api/public/businesses/{setup['slug']}/days",
        params={"service_id": service["id"], "from_day": str(day), "days": 3},
    )
    assert response.status_code == 200, response.text
    days = response.json()["days"]
    # Open 9 to 13 with a 60-minute service: starts every 15 minutes from 9:00 to 12:00.
    assert [d["free"] for d in days] == [0, 13, 13]
    assert days[0]["date"] == str(day)


async def test_each_service_says_its_first_free_time(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    response = await other_client.get(f"/api/public/businesses/{setup['slug']}/soonest")
    assert response.status_code == 200, response.text
    [soonest] = response.json()
    assert soonest["service_id"] == setup["service"]["id"]
    first = datetime.fromisoformat(soonest["starts_at"])
    assert first > datetime.now(first.tzinfo)
