from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_a_customer_alert_shows_on_their_bookings(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    created = await book(other_client, setup, at(day, 9))
    [customer] = (await client.get("/api/customers")).json()
    assert customer["alert"] == ""
    saved = await client.patch(
        f"/api/customers/{customer['id']}", json={"alert": "  Alérgica al látex "}
    )
    assert saved.json()["alert"] == "Alérgica al látex"
    [booking] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert booking["customer"]["alert"] == "Alérgica al látex"
    # The customer's own link never shows it.
    mine = await other_client.get(f"/api/public/bookings/{created['manage_token']}")
    assert "látex" not in mine.text
    too_long = await client.patch(f"/api/customers/{customer['id']}", json={"alert": "x" * 201})
    assert too_long.status_code == 422
    cleared = await client.patch(f"/api/customers/{customer['id']}", json={"alert": ""})
    assert cleared.json()["alert"] == ""
