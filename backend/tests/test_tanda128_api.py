"""Tanda 128: running late today, seen by customers and told to them."""

from httpx import AsyncClient
from sqlalchemy import text
from sqlalchemy.ext.asyncio import AsyncEngine

from tests.helpers import a_week_ahead, at
from tests.test_tanda122_api import body, free


async def test_a_delay_shows_on_today_bookings_and_goes_away(
    client: AsyncClient, other_client: AsyncClient, engine: AsyncEngine
) -> None:
    setup = await free(client)
    url = f"/api/public/businesses/{setup['slug']}"
    made = await other_client.post(f"{url}/bookings", json=body(setup, at(a_week_ahead(), 9)))
    assert made.status_code == 201, made.text
    token = made.json()["manage_token"]
    assert (await client.get("/api/business/delay")).json()["minutes"] == 0
    too_much = await client.put("/api/business/delay", json={"minutes": 500})
    assert too_much.status_code == 422
    # The booking is next week: nobody to tell, and the booking shows no delay.
    set_ = await client.put("/api/business/delay", json={"minutes": 20, "tell": True})
    assert set_.json() == {"minutes": 20, "told": 0}
    assert (await other_client.get(url)).json()["delay_minutes"] == 20
    assert (await other_client.get(f"/api/public/bookings/{token}")).json()["delay_minutes"] == 0
    # Moved to later today, it shows the delay and gets the message.
    async with engine.begin() as conn:
        await conn.execute(
            text(
                "update bookings set starts_at = now() + interval '5 minutes', "
                "ends_at = now() + interval '65 minutes'"
            )
        )
    told = await client.put("/api/business/delay", json={"minutes": 30, "tell": True})
    assert told.json() == {"minutes": 30, "told": 1}
    assert (await other_client.get(f"/api/public/bookings/{token}")).json()["delay_minutes"] == 30
    # A delay set another day is gone.
    async with engine.begin() as conn:
        await conn.execute(text("update businesses set delay_on = current_date - 2"))
    assert (await other_client.get(url)).json()["delay_minutes"] == 0
    assert (await client.get("/api/business/delay")).json()["minutes"] == 0
    back = await client.put("/api/business/delay", json={"minutes": 0})
    assert back.json()["minutes"] == 0
