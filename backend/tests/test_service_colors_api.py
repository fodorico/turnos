from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_a_service_color_shows_in_the_agenda(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service_id = setup["service"]["id"]
    assert setup["service"]["color"] == ""
    updated = await client.patch(f"/api/services/{service_id}", json={"color": "#1E88E5"})
    assert updated.json()["color"] == "#1E88E5"
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    [booking] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert booking["service"] == {"id": service_id, "name": "Corte", "color": "#1E88E5"}
    cleared = await client.patch(f"/api/services/{service_id}", json={"color": ""})
    assert cleared.json()["color"] == ""
    wrong = await client.patch(f"/api/services/{service_id}", json={"color": "azul"})
    assert wrong.status_code == 422
