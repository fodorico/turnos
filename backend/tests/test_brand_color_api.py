from httpx import AsyncClient

from tests.helpers import set_up_business


async def test_the_business_picks_its_own_color(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    assert (await client.get("/api/business")).json()["brand_color"] == ""
    saved = await client.patch("/api/business", json={"brand_color": "#8E24AA"})
    assert saved.status_code == 200, saved.text
    assert saved.json()["brand_color"] == "#8E24AA"
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["brand_color"] == "#8E24AA"
    assert (await client.patch("/api/business", json={"brand_color": "violeta"})).status_code == 422
    assert (await client.patch("/api/business", json={"brand_color": ""})).json()[
        "brand_color"
    ] == ""
