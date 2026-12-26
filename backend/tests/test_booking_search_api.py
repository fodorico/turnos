from datetime import timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business, sign_up


async def _book(client: AsyncClient, setup: dict[str, Any], starts_at: str, **who: str) -> None:
    response = await client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": starts_at,
            "customer": customer(**who),
        },
    )
    assert response.status_code == 201, response.text


async def test_bookings_are_found_by_name_phone_or_email(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await _book(other_client, setup, at(day + timedelta(days=1), 9), full_name="Lucía Pérez")
    await _book(other_client, setup, at(day, 9), full_name="Lucía Pérez")
    await _book(other_client, setup, at(day, 10), full_name="Marcos Díaz", phone="11 4444-1234")
    by_name = (await client.get("/api/bookings/search", params={"q": "lucía"})).json()
    assert [b["customer"]["full_name"] for b in by_name] == ["Lucía Pérez", "Lucía Pérez"]
    # Soonest first.
    assert by_name[0]["starts_at"] < by_name[1]["starts_at"]
    by_phone = (await client.get("/api/bookings/search", params={"q": "4444-12"})).json()
    assert [b["customer"]["full_name"] for b in by_phone] == ["Marcos Díaz"]
    assert (await client.get("/api/bookings/search", params={"q": "nadie"})).json() == []
    short = await client.get("/api/bookings/search", params={"q": "a"})
    assert short.status_code == 422


async def test_another_business_bookings_are_not_found(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await _book(other_client, setup, at(a_week_ahead(), 9), full_name="Lucía Pérez")
    await sign_up(other_client, email="otra@example.com", business_name="Otra")
    found = (await other_client.get("/api/bookings/search", params={"q": "Lucía"})).json()
    assert found == []
