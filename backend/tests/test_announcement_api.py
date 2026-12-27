from httpx import AsyncClient

from tests.helpers import set_up_business


async def test_the_business_shows_a_notice_on_its_page(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    url = f"/api/public/businesses/{setup['slug']}"
    assert (await other_client.get(url)).json()["announcement"] == ""
    saved = await client.patch("/api/business", json={"announcement": "  Cerramos el 1 de enero. "})
    assert saved.status_code == 200, saved.text
    assert saved.json()["announcement"] == "Cerramos el 1 de enero."
    assert (await other_client.get(url)).json()["announcement"] == "Cerramos el 1 de enero."
    too_long = await client.patch("/api/business", json={"announcement": "x" * 301})
    assert too_long.status_code == 422
    await client.patch("/api/business", json={"announcement": ""})
    assert (await other_client.get(url)).json()["announcement"] == ""
