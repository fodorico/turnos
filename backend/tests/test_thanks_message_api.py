from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_the_message_after_a_visit_can_be_the_business_own(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    saved = await client.patch(
        "/api/business", json={"thanks_message": "  ¡Gracias! Te esperamos de nuevo.  "}
    )
    assert saved.json()["thanks_message"] == "¡Gracias! Te esperamos de nuevo."
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    items = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(f"/api/bookings/{items[0]['id']}/status", json={"status": "completed"})
    outbox = (await client.get("/api/notifications")).json()
    [message] = [m for m in outbox if m["kind"] == "review_request"]
    assert "¡Gracias! Te esperamos de nuevo. ¿Cómo te fue?" in message["body"]
    assert "gracias por venir" not in message["body"]
    too_long = await client.patch("/api/business", json={"thanks_message": "x" * 301})
    assert too_long.status_code == 422
