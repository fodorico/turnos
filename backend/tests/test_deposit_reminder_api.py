from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


def deposit_reminders(outbox: list[dict[str, Any]]) -> list[dict[str, Any]]:
    return [item for item in outbox if item["kind"] == "deposit_reminder"]


async def test_a_reminder_goes_before_the_deposit_hold_ends(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    booked = await book(other_client, setup, at(a_week_ahead(), 9))
    assert booked["status"] == "pending_deposit"
    [reminder] = deposit_reminders((await client.get("/api/notifications")).json())
    assert reminder["status"] == "scheduled"
    assert "sigue reservado hasta las" in reminder["body"]
    assert "/turno/" in reminder["body"] or "Tu reserva:" in reminder["body"]
    # Paying the deposit takes it off.
    reference = str(booked["checkout_url"]).split("/pagar/")[1].split("?")[0]
    await other_client.post(f"/api/payments/mock/{reference}", json={"approved": True})
    [after] = deposit_reminders((await client.get("/api/notifications")).json())
    assert after["status"] == "cancelled"


async def test_a_short_hold_gets_no_reminder(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    await client.patch("/api/business", json={"deposit_hold_minutes": 15})
    await book(other_client, setup, at(a_week_ahead(), 9))
    assert deposit_reminders((await client.get("/api/notifications")).json()) == []
