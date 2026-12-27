from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_messages_greet_customers_as_they_like(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    ana = (await client.get("/api/customers")).json()[0]
    await client.patch(f"/api/customers/{ana['id']}", json={"preferred_name": "Anita"})
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    resent = await client.post(f"/api/bookings/{found[0]['id']}/resend")
    assert resent.status_code == 200, resent.text
    outbox = (await client.get("/api/notifications")).json()
    assert any(n["body"].startswith("Hola Anita,") for n in outbox)
    assert any(n["body"].startswith("Hola Ana Gómez") for n in outbox)
