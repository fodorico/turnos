"""Tanda 123: automations and consultation forms."""

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at
from tests.test_tanda121_api import panel_id
from tests.test_tanda122_api import body, complete, free


async def test_automations_send_tag_and_give_points(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await free(client)
    nothing = await client.post(
        "/api/automations", json={"name": "Vacía", "trigger": "booking.completed"}
    )
    assert nothing.json()["detail"] == "does_nothing"
    made = await client.post(
        "/api/automations",
        json={
            "name": "Cuidados",
            "trigger": "booking.completed",
            "delay_hours": 24,
            "message": "Hola {nombre}, gracias por venir a {negocio} por {servicio}.",
            "add_tag": "Cuidados",
        },
    )
    assert made.status_code == 201, made.text
    first = await client.post(
        "/api/automations",
        json={"name": "Bienvenida", "trigger": "first_visit", "give_points": 20},
    )
    assert first.status_code == 201
    wrong = await client.post(
        "/api/automations",
        json={"name": "X", "trigger": "booking.created", "message": "Hola", "service_id": 999999},
    )
    assert wrong.status_code == 404
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    booked = (await other_client.post(url, json=body(setup, at(day, 9)))).json()
    bid = await panel_id(client, booked)
    await complete(client, bid)
    outbox = (await client.get("/api/notifications")).json()
    assert any("gracias por venir a" in n["body"] for n in outbox)
    customer = (await client.get("/api/customers")).json()[0]
    assert "Cuidados" in customer["tags"]
    points = (await client.get(f"/api/customers/{customer['id']}/points")).json()
    assert points["points"] == 20
    rules = (await client.get("/api/automations")).json()
    assert [r["runs"] for r in rules] == [1, 1]
    # A second visit isn't a first one.
    again = (await other_client.post(url, json=body(setup, at(day, 11)))).json()
    await complete(client, await panel_id(client, again))
    rules = (await client.get("/api/automations")).json()
    assert [r["runs"] for r in rules] == [2, 1]
    off = await client.put(
        f"/api/automations/{rules[0]['id']}",
        json={**{k: rules[0][k] for k in ("name", "trigger", "message")}, "is_active": False},
    )
    assert off.status_code == 200 and not off.json()["is_active"]
    gone = await client.delete(f"/api/automations/{rules[1]['id']}")
    assert gone.status_code == 204


async def test_forms_go_out_with_the_booking_and_are_filled(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await free(client)
    bad = await client.post(
        "/api/forms",
        json={"name": "Ficha", "fields": [{"label": "¿Tipo?", "kind": "choice", "options": ["A"]}]},
    )
    assert bad.json()["detail"] == "invalid_options"
    form = await client.post(
        "/api/forms",
        json={
            "name": "Ficha de salud",
            "intro": "Nos ayuda a cuidarte.",
            "fields": [
                {"label": "¿Tenés alergias?", "kind": "yes_no", "required": True},
                {"label": "Medicación", "kind": "text"},
            ],
            "service_ids": [setup["service"]["id"]],
            "ask_name": True,
        },
    )
    assert form.status_code == 201, form.text
    day = a_week_ahead()
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    booked = (await other_client.post(url, json=body(setup, at(day, 9)))).json()
    view = (await other_client.get(f"/api/public/bookings/{booked['manage_token']}")).json()
    assert view["pending_forms"][0]["name"] == "Ficha de salud"
    token = view["pending_forms"][0]["url"].rsplit("/", 1)[1]
    outbox = (await client.get("/api/notifications")).json()
    assert any(f"/formulario/{token}" in n["body"] for n in outbox)
    page = (await other_client.get(f"/api/public/forms/{token}")).json()
    assert page["form_name"] == "Ficha de salud" and not page["done"]
    missing = await other_client.post(f"/api/public/forms/{token}", json={"answers": ["Sí", ""]})
    assert missing.json()["detail"] == "missing_name"
    wrong = await other_client.post(
        f"/api/public/forms/{token}", json={"answers": ["Tal vez", ""], "signed_name": "Ana"}
    )
    assert wrong.json()["detail"] == "invalid_answer"
    filled = await other_client.post(
        f"/api/public/forms/{token}",
        json={"answers": ["Sí", "Ibuprofeno"], "signed_name": "Ana Pérez"},
    )
    assert filled.status_code == 200 and filled.json()["done"]
    twice = await other_client.post(
        f"/api/public/forms/{token}", json={"answers": ["No", ""], "signed_name": "Ana"}
    )
    assert twice.json()["detail"] == "form_done"
    answers = (await client.get("/api/form-requests", params={"pending": False})).json()
    assert answers[0]["answers"][0] == {"question": "¿Tenés alergias?", "answer": "Sí"}
    assert answers[0]["signed_name"] == "Ana Pérez"
    # Filled once and asked only once: the next booking sends nothing.
    await other_client.post(url, json=body(setup, at(day, 11)))
    assert len((await client.get("/api/form-requests")).json()) == 1
    forms = (await client.get("/api/forms")).json()
    assert forms[0]["sent"] == 1 and forms[0]["filled"] == 1
    # Sent by hand to the same customer, it makes a new link.
    sent = await client.post(
        f"/api/forms/{forms[0]['id']}/send", json={"customer_id": answers[0]["customer_id"]}
    )
    assert sent.status_code == 201 and sent.json()["done_at"] is None
    view = (await other_client.get(f"/api/public/bookings/{booked['manage_token']}")).json()
    assert len(view["pending_forms"]) == 1
    assert (await client.delete(f"/api/forms/{forms[0]['id']}")).status_code == 204
