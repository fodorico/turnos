from datetime import date, datetime, time, timedelta
from typing import Any
from zoneinfo import ZoneInfo

from httpx import AsyncClient

from tests.conftest import PASSWORD

TZ = ZoneInfo("America/Argentina/Buenos_Aires")


async def sign_up(client: AsyncClient, email: str = "owner@example.com", **fields: Any) -> Any:
    body = {
        "business_name": "Peluquería Doña Rosa",
        "full_name": "Rosa Pérez",
        "email": email,
        "password": PASSWORD,
        **fields,
    }
    response = await client.post("/api/auth/signup", json=body)
    assert response.status_code == 201, response.text
    return response.json()


async def set_up_business(
    client: AsyncClient, deposit_kind: str = "percent", deposit_value: int = 30
) -> dict[str, Any]:
    """A business open 9 to 13 every day, with one resource and a 60-minute service at $10.000
    that asks for the given deposit."""
    await sign_up(client)
    resource = await client.post("/api/resources", json={"name": "Rosa", "kind": "Profesional"})
    assert resource.status_code == 201, resource.text
    resource_id = resource.json()["id"]
    hours = [{"weekday": day, "starts": "09:00", "ends": "13:00"} for day in range(7)]
    response = await client.put(f"/api/resources/{resource_id}/hours", json={"hours": hours})
    assert response.status_code == 200, response.text
    service = await client.post(
        "/api/services",
        json={
            "name": "Corte",
            "duration_minutes": 60,
            "price_minor": 1_000_000,
            "deposit_kind": deposit_kind,
            "deposit_value": deposit_value,
            "resource_ids": [resource_id],
        },
    )
    assert service.status_code == 201, service.text
    business = (await client.get("/api/business")).json()
    return {"slug": business["slug"], "resource_id": resource_id, "service": service.json()}


def a_week_ahead() -> date:
    return datetime.now(TZ).date() + timedelta(days=7)


def at(day: date, hour: int, minute: int = 0) -> str:
    return datetime.combine(day, time(hour, minute), tzinfo=TZ).isoformat()


def customer(**fields: Any) -> dict[str, Any]:
    return {"full_name": "Ana Gómez", "phone": "+54 9 11 5555-0000", **fields}


async def book(client: AsyncClient, setup: dict[str, Any], starts_at: str) -> Any:
    response = await client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={"service_id": setup["service"]["id"], "starts_at": starts_at, "customer": customer()},
    )
    assert response.status_code == 201, response.text
    return response.json()
