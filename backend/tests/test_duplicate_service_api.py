from httpx import AsyncClient

from tests.helpers import set_up_business


async def test_a_service_is_copied_with_its_extras(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    service = setup["service"]
    await client.patch(
        f"/api/services/{service['id']}",
        json={
            "color": "#43A047",
            "questions": [{"label": "¿Largo del pelo?", "required": True}],
        },
    )
    await client.post(
        f"/api/services/{service['id']}/extras",
        json={"name": "Lavado", "price_minor": 200_000, "minutes": 10},
    )
    copied = await client.post(f"/api/services/{service['id']}/duplicate")
    assert copied.status_code == 201, copied.text
    copy = copied.json()
    assert copy["id"] != service["id"]
    assert copy["name"] == "Corte (copia)"
    assert copy["is_active"] is False
    assert copy["color"] == "#43A047"
    assert copy["resource_ids"] == service["resource_ids"]
    assert [q["label"] for q in copy["questions"]] == ["¿Largo del pelo?"]
    assert copy["price_minor"] == service["price_minor"]
    extras = (await client.get(f"/api/services/{copy['id']}/extras")).json()
    assert [(e["name"], e["price_minor"], e["minutes"]) for e in extras] == [
        ("Lavado", 200_000, 10)
    ]
    # Staff can't, and another business's service isn't found.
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
    refused = await other_client.post(f"/api/services/{service['id']}/duplicate")
    assert refused.status_code == 403
    missing = await client.post("/api/services/999999/duplicate")
    assert missing.status_code == 404
