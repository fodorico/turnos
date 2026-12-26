import csv
import io
from datetime import datetime, timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, customer, set_up_business


async def _panel_visit(
    client: AsyncClient, setup: dict[str, Any], starts_at: datetime, phone: str, name: str
) -> Any:
    """A booking taken from the panel and marked as attended."""
    created = await client.post(
        "/api/bookings",
        json={
            "service_id": setup["service"]["id"],
            "resource_id": setup["resource_id"],
            "starts_at": starts_at.isoformat(),
            "customer": customer(phone=phone, full_name=name),
        },
    )
    assert created.status_code == 201, created.text
    done = await client.post(
        f"/api/bookings/{created.json()['id']}/status", json={"status": "completed"}
    )
    assert done.status_code == 200, done.text
    return created.json()


def _days_ago(days: int, hour: int = 10) -> datetime:
    return (datetime.now(TZ) - timedelta(days=days)).replace(
        hour=hour, minute=0, second=0, microsecond=0
    )


async def test_the_loyalty_card_fills_and_the_reward_is_given(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    updated = await client.patch(
        "/api/business", json={"loyalty_visits": 3, "loyalty_reward": "Un corte gratis"}
    )
    assert updated.json()["loyalty_visits"] == 3
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["loyalty_visits"] == 3
    assert page["loyalty_reward"] == "Un corte gratis"
    for days in (30, 20, 10):
        visit = await _panel_visit(client, setup, _days_ago(days), "1155550001", "Ana Gómez")
    ana = (await client.get(f"/api/customers/{visit['customer']['id']}")).json()
    assert ana["loyalty_stamps"] == 3
    assert ana["reward_ready"] is True
    outbox = (await client.get("/api/notifications")).json()
    assert [m["kind"] for m in outbox].count("loyalty") == 1
    assert any("Un corte gratis" in m["body"] for m in outbox if m["kind"] == "loyalty")
    given = await client.post(f"/api/customers/{ana['id']}/reward")
    assert given.status_code == 200, given.text
    assert given.json()["loyalty_stamps"] == 0
    assert given.json()["reward_ready"] is False
    again = await client.post(f"/api/customers/{ana['id']}/reward")
    assert again.status_code == 409
    assert again.json()["detail"] == "no_reward"


async def test_inactive_customers_are_those_who_stopped_coming(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    await _panel_visit(client, setup, _days_ago(90), "1155550001", "Ana Gómez")
    await _panel_visit(client, setup, _days_ago(5), "1155550002", "Bruno Díaz")
    # Carla came long ago but booked again.
    await _panel_visit(client, setup, _days_ago(100, hour=11), "1155550003", "Carla Ruiz")
    await client.post(
        "/api/bookings",
        json={
            "service_id": setup["service"]["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(a_week_ahead(), 9),
            "customer": customer(phone="1155550003", full_name="Carla Ruiz"),
        },
    )
    inactive = (await client.get("/api/customers", params={"inactive_days": 60})).json()
    assert [item["full_name"] for item in inactive] == ["Ana Gómez"]


async def test_campaigns_reach_only_customers_who_accept_promotions(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    for hour, phone, name, yes in (
        (9, "1155550001", "Ana Gómez", True),
        (10, "1155550002", "Bruno Díaz", False),
    ):
        response = await other_client.post(
            f"/api/public/businesses/{setup['slug']}/bookings",
            json={
                "service_id": setup["service"]["id"],
                "starts_at": at(day, hour),
                "customer": customer(phone=phone, full_name=name, accepts_marketing=yes),
            },
        )
        assert response.status_code == 201, response.text
    audience = await client.post("/api/campaigns/audience", json={})
    assert audience.json() == {"recipients": 1}
    sent = await client.post(
        "/api/campaigns", json={"body": "Hola {nombre}, 20% off en color esta semana"}
    )
    assert sent.status_code == 201, sent.text
    assert sent.json()["recipients"] == 1
    messages = [
        m for m in (await client.get("/api/notifications")).json() if m["kind"] == "campaign"
    ]
    assert len(messages) == 1
    assert messages[0]["body"].startswith("Hola Ana, 20% off")
    assert "BAJA" in messages[0]["body"]
    assert len((await client.get("/api/campaigns")).json()) == 1
    nobody = await client.post("/api/campaigns", json={"body": "Hola a los VIP", "tag": "VIP"})
    assert nobody.status_code == 422
    assert nobody.json()["detail"] == "no_recipients"
    # Ana says no more: the business turns it off on her card.
    ana = next(
        c for c in (await client.get("/api/customers")).json() if c["full_name"] == "Ana Gómez"
    )
    assert ana["accepts_marketing"] is True
    await client.patch(f"/api/customers/{ana['id']}", json={"accepts_marketing": False})
    assert (await client.post("/api/campaigns/audience", json={})).json() == {"recipients": 0}


async def test_customers_export_and_import_as_csv(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    await _panel_visit(client, setup, _days_ago(3), "1155550001", "=Ana Gómez")
    exported = await client.get("/api/customers/export.csv")
    assert exported.status_code == 200
    assert exported.headers["content-type"].startswith("text/csv")
    rows = list(csv.reader(io.StringIO(exported.text.lstrip("\ufeff"))))
    assert rows[0][:2] == ["nombre", "telefono"]
    # A name starting with = can't run as a formula in a spreadsheet.
    assert rows[1][0] == "'=Ana Gómez"
    assert rows[1][6] == "1"

    imported = await client.post(
        "/api/customers/import",
        json={
            "csv": "Nombre;Teléfono;Email;Etiquetas\n"
            'Ana Gómez;11 5555-0001;ana@example.com;"VIP, Frecuente"\n'
            "Pedro Paz;11 5555 0009;;\n"
            ";11 5555 0010;;\n"
            "Pedro Paz;11 5555 0009;;\n"
        },
    )
    assert imported.status_code == 200, imported.text
    body = imported.json()
    assert body["created"] == 1
    assert body["updated"] == 1
    assert [skip["line"] for skip in body["skipped"]] == [4, 5]
    names = {c["full_name"]: c for c in (await client.get("/api/customers")).json()}
    assert "Pedro Paz" in names
    assert names["Ana Gómez"]["tags"] == ["VIP", "Frecuente"]
    assert names["Ana Gómez"]["email"] == "ana@example.com"
    missing = await client.post("/api/customers/import", json={"csv": "a,b\n1,2\n"})
    assert missing.json()["detail"] == "missing_columns"

    bookings = await client.get(
        "/api/bookings/export.csv",
        params={"from": at(a_week_ahead() - timedelta(days=30), 0), "to": at(a_week_ahead(), 0)},
    )
    lines = list(csv.reader(io.StringIO(bookings.text.lstrip("\ufeff"))))
    assert lines[0][0] == "fecha"
    assert len(lines) == 2
    assert lines[1][7] == "completed"


async def test_staff_cant_export_import_or_send_campaigns(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    await set_up_business(client)
    await client.post(
        "/api/staff",
        json={
            "email": "julian@example.com",
            "full_name": "Julián",
            "password": "correct horse battery",
        },
    )
    await other_client.post(
        "/api/auth/login", json={"email": "julian@example.com", "password": "correct horse battery"}
    )
    assert (await other_client.get("/api/customers/export.csv")).status_code == 403
    assert (
        await other_client.post("/api/customers/import", json={"csv": "nombre,telefono\n"})
    ).status_code == 403
    assert (
        await other_client.post("/api/campaigns", json={"body": "Promo de verano"})
    ).status_code == 403
