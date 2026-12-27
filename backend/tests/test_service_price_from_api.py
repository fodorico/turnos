from httpx import AsyncClient

from tests.helpers import set_up_business


async def test_a_service_can_show_where_its_price_starts(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    service = setup["service"]
    assert service["price_from"] is False
    saved = await client.patch(f"/api/services/{service['id']}", json={"price_from": True})
    assert saved.json()["price_from"] is True
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["price_from"] is True
    copy = await client.post(f"/api/services/{service['id']}/duplicate")
    assert copy.json()["price_from"] is True
