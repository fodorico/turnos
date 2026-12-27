from httpx import AsyncClient

from tests.helpers import set_up_business


async def test_a_professional_has_a_few_words_on_the_booking_page(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    resource_id = setup["service"]["resource_ids"][0]
    saved = await client.patch(
        f"/api/resources/{resource_id}", json={"bio": "  Diez años cortando.  "}
    )
    assert saved.status_code == 200
    assert saved.json()["bio"] == "Diez años cortando."
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["resources"][0]["bio"] == "Diez años cortando."
    created = await client.post("/api/resources", json={"name": "Julián", "bio": "Barbero."})
    assert created.json()["bio"] == "Barbero."
    too_long = await client.patch(f"/api/resources/{resource_id}", json={"bio": "x" * 301})
    assert too_long.status_code == 422
