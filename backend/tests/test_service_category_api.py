from httpx import AsyncClient

from tests.helpers import set_up_business


async def test_services_carry_their_category(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    service = setup["service"]
    assert service["category"] == ""
    changed = await client.patch(f"/api/services/{service['id']}", json={"category": "  Cortes "})
    assert changed.status_code == 200, changed.text
    assert changed.json()["category"] == "Cortes"
    color = await client.post(
        "/api/services",
        json={
            "name": "Tintura",
            "duration_minutes": 90,
            "price_minor": 2_000_000,
            "resource_ids": [setup["resource_id"]],
            "category": "Color",
        },
    )
    assert color.json()["category"] == "Color"
    page = (await client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert [(s["name"], s["category"]) for s in page["services"]] == [
        ("Corte", "Cortes"),
        ("Tintura", "Color"),
    ]
    copy = (await client.post(f"/api/services/{service['id']}/duplicate")).json()
    assert copy["category"] == "Cortes"
    too_long = await client.patch(f"/api/services/{service['id']}", json={"category": "x" * 61})
    assert too_long.status_code == 422
