from datetime import timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


async def test_the_team_keeps_a_note_for_each_day(client: AsyncClient) -> None:
    await set_up_business(client)
    day = a_week_ahead().isoformat()
    saved = await client.put(
        f"/api/days/{day}/note", json={"body": "  Llega el proveedor a las 10. "}
    )
    assert saved.status_code == 200, saved.text
    assert saved.json() == {"day": day, "body": "Llega el proveedor a las 10."}
    listed = await client.get(f"/api/days/notes?from={day}&to={day}")
    assert listed.json() == [{"day": day, "body": "Llega el proveedor a las 10."}]
    await client.put(f"/api/days/{day}/note", json={"body": "Cubre Rosa"})
    assert (await client.get(f"/api/days/notes?from={day}&to={day}")).json()[0][
        "body"
    ] == "Cubre Rosa"
    await client.put(f"/api/days/{day}/note", json={"body": ""})
    assert (await client.get(f"/api/days/notes?from={day}&to={day}")).json() == []


async def test_a_notice_reaches_everyone_booked_that_day_once(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 10))
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 11),
            "customer": customer(full_name="Luis Díaz", phone="+54 9 11 5555-1111"),
        },
    )
    nobody = await client.post(
        f"/api/days/{(day + timedelta(days=1)).isoformat()}/notice",
        json={"body": "Vamos atrasados"},
    )
    assert nobody.status_code == 422
    assert nobody.json()["detail"] == "no_recipients"
    sent = await client.post(
        f"/api/days/{day.isoformat()}/notice", json={"body": "Vamos 20 minutos atrasados."}
    )
    assert sent.status_code == 200, sent.text
    assert sent.json() == {"recipients": 2}
    notices = [n for n in (await client.get("/api/notifications")).json() if n["kind"] == "notice"]
    assert len(notices) == 2
    assert {n["customer_name"] for n in notices} == {"Ana Gómez", "Luis Díaz"}
    assert all("Vamos 20 minutos atrasados." in n["body"] for n in notices)


async def test_the_owner_cancels_a_whole_day_and_closes_it(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 11))
    done = await client.post(f"/api/days/{day.isoformat()}/cancel", json={"reason": "Corte de luz"})
    assert done.status_code == 200, done.text
    assert done.json() == {"cancelled": 2, "closed": True}
    agenda = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert len(agenda) == 2
    assert all(b["status"] == "cancelled" and b["cancel_reason"] == "Corte de luz" for b in agenda)
    closures = (await client.get("/api/business/closures")).json()
    assert [c["reason"] for c in closures] == ["Corte de luz"]
    slots = (
        await other_client.get(
            f"/api/public/businesses/{setup['slug']}/availability",
            params={"service_id": setup["service"]["id"], "day": day.isoformat()},
        )
    ).json()
    assert slots["slots"] == []
