from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business, sign_up


async def test_the_team_keeps_a_note_the_customer_never_sees(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    created = await book(other_client, setup, at(day, 9))
    [booking] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert booking["staff_note"] == ""
    saved = await client.put(
        f"/api/bookings/{booking['id']}/staff-note", json={"note": "  Traer la tintura 6.1  "}
    )
    assert saved.status_code == 200, saved.text
    assert saved.json()["staff_note"] == "Traer la tintura 6.1"
    [listed] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert listed["staff_note"] == "Traer la tintura 6.1"
    public = (await other_client.get(f"/api/public/bookings/{created['manage_token']}")).json()
    assert "staff_note" not in public
    assert "Traer la tintura" not in str(public)
    too_long = await client.put(
        f"/api/bookings/{booking['id']}/staff-note", json={"note": "x" * 1001}
    )
    assert too_long.status_code == 422
    cleared = await client.put(f"/api/bookings/{booking['id']}/staff-note", json={"note": ""})
    assert cleared.json()["staff_note"] == ""


async def test_another_business_cant_write_the_note(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    [booking] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await sign_up(other_client, email="other@example.com")
    response = await other_client.put(
        f"/api/bookings/{booking['id']}/staff-note", json={"note": "hola"}
    )
    assert response.status_code == 404
