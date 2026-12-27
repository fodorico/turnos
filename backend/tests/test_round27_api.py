from datetime import UTC, datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": customer(),
        **fields,
    }


async def test_a_private_page_needs_its_code_and_keeps_the_link_origin(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"booking_code": "SOCIOS", "ask_insurance": True})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["needs_code"] is True and page["ask_insurance"] is True
    assert "booking_code" not in page
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    day = a_week_ahead()
    no_code = await other_client.post(url, json=body(setup, at(day, 9)))
    assert no_code.json()["detail"] == "code_required"
    made = await other_client.post(
        url,
        json=body(setup, at(day, 9), access_code="socios", ref="instagram", insurance="OSDE 210"),
    )
    assert made.status_code == 201, made.text
    listed = await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    assert listed.json()[0]["ref"] == "instagram"
    assert listed.json()[0]["customer"]["insurance"] == "OSDE 210"
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    assert report["refs"] == [{"reason": "instagram", "count": 1}]


async def test_seasonal_services_and_panel_only_professionals(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    service_url = f"/api/services/{setup['service']['id']}"
    saved = await client.patch(service_url, json={"available_from": str(day + timedelta(days=1))})
    assert saved.json()["available_from"] == str(day + timedelta(days=1))
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    early = await other_client.post(url, json=body(setup, at(day, 9)))
    assert early.json()["detail"] == "day_not_offered"
    await client.patch(service_url, json={"available_from": None})
    await client.patch(f"/api/resources/{setup['resource_id']}", json={"online": False})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["resources"] == []
    hidden = await other_client.post(url, json=body(setup, at(day, 9)))
    assert hidden.status_code == 422
    await client.patch(f"/api/resources/{setup['resource_id']}", json={"online": True})
    await book(other_client, setup, at(day, 9))


async def test_away_professional_no_messages_history_and_gift_card_words(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    start = datetime.now(UTC) - timedelta(hours=1)
    off = await client.post(
        f"/api/resources/{setup['resource_id']}/time-off",
        json={
            "starts_at": start.isoformat(),
            "ends_at": (start + timedelta(days=3)).isoformat(),
            "reason": "Vacaciones",
        },
    )
    assert off.status_code == 201, off.text
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["resources"][0]["away_until"] is not None
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    [person] = (await client.get("/api/customers")).json()
    quiet = await client.patch(f"/api/customers/{person['id']}", json={"no_messages": True})
    assert quiet.json()["no_messages"] is True
    await book(other_client, setup, at(day, 11))
    history = (await client.get("/api/notifications", params={"customer_id": person["id"]})).json()
    assert history and all(m["customer_name"] == "Ana Gómez" for m in history)
    assert history[0]["status"] == "muted"
    card = await client.post(
        "/api/gift-cards",
        json={"amount_minor": 1_000_000, "recipient": "Sol", "message": "¡Feliz cumple!"},
    )
    assert card.status_code == 201, card.text
    checked = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/gift-cards/check",
        json={"code": card.json()["code"]},
    )
    assert checked.json()["message"] == "¡Feliz cumple!"
