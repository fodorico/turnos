"""What search engines read: the business's structured data, robots.txt and the sitemap."""

import json
import re

from httpx import AsyncClient

from tests.helpers import set_up_business


async def test_the_business_page_carries_its_structured_data(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    page = await other_client.get(f"/{setup['slug']}")
    assert page.status_code == 200
    found = re.search(r'<script type="application/ld\+json">(.*?)</script>', page.text)
    assert found, page.text[:500]
    data = json.loads(found.group(1))
    assert data["@type"] == "LocalBusiness"
    assert data["url"].endswith(f"/{setup['slug']}")
    assert data["openingHoursSpecification"]
    assert '<link rel="canonical"' in page.text


async def test_the_business_s_words_cant_close_the_data_block(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    await client.patch("/api/business", json={"description": "</script><script>alert(1)</script>"})
    page = await other_client.get(f"/{setup['slug']}")
    assert "</script><script>alert(1)" not in page.text


async def test_robots_keeps_bookings_out_and_points_at_the_sitemap(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    robots = await other_client.get("/robots.txt")
    assert "Disallow: /turno/" in robots.text
    assert "Sitemap: " in robots.text
    sitemap = await other_client.get("/sitemap.xml")
    assert sitemap.headers["content-type"].startswith("application/xml")
    assert f"/{setup['slug']}</loc>" in sitemap.text


async def test_a_business_cant_take_an_address_the_web_uses(client: AsyncClient) -> None:
    from tests.helpers import sign_up

    taken = await client.post(
        "/api/auth/signup",
        json={
            "business_name": "Mis Turnos",
            "full_name": "Ana",
            "email": "ana@example.com",
            "password": "correct horse battery",
            "slug": "mis-turnos",
        },
    )
    assert taken.status_code == 409
    await sign_up(client)
    renamed = await client.patch("/api/business", json={"slug": "panel"})
    assert renamed.status_code == 409


async def test_a_business_named_like_a_web_address_gets_another_slug(client: AsyncClient) -> None:
    from tests.helpers import sign_up

    await sign_up(client, business_name="Panel")
    business = (await client.get("/api/business")).json()
    assert business["slug"] != "panel"
