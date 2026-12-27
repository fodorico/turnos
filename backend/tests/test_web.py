from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_the_booking_web_is_served_on_every_customer_link(client: AsyncClient) -> None:
    for path in (
        "/",
        "/mis-turnos",
        "/peluqueria-dona-rosa",
        "/demo/reservar/3",
        "/turno/abc",
        "/pagar/xyz",
    ):
        response = await client.get(path)
        assert response.status_code == 200, path
        assert response.headers["content-type"].startswith("text/html")
        assert '<script type="module" src="/static/app.js?v=' in response.text
        assert response.headers["cache-control"] == "no-cache"
        assert "frame-ancestors 'none'" in response.headers["content-security-policy"]
    script = await client.get("/static/app.js")
    assert script.status_code == 200
    assert "javascript" in script.headers["content-type"]
    assert (await client.get("/static/style.css")).status_code == 200


async def test_the_web_files_are_kept_by_version_and_compressed(client: AsyncClient) -> None:
    """The page names its script by version, which the browser keeps for a year; asked for
    without one, it checks each time. Both travel compressed."""
    page = (await client.get("/")).text
    src = page.split('<script type="module" src="')[1].split('"')[0]
    kept = await client.get(src, headers={"Accept-Encoding": "gzip"})
    assert kept.status_code == 200
    assert kept.headers["cache-control"] == "public, max-age=31536000, immutable"
    assert kept.headers["content-encoding"] == "gzip"
    assert "max-age" not in (await client.get("/static/app.js")).headers["cache-control"]
    tag = (await client.get("/static/app.js")).headers["etag"]
    again = await client.get("/static/app.js", headers={"If-None-Match": tag})
    assert again.status_code == 304


async def test_the_api_keeps_its_routes(client: AsyncClient) -> None:
    assert (await client.get("/api/health")).json()["status"] == "ok"
    assert (await client.get("/api/public/businesses/nadie")).status_code == 404
    assert (await client.get("/openapi.json")).status_code == 200


async def test_links_sent_to_customers_open_pages_of_this_web(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    created = await book(other_client, setup, at(a_week_ahead(), 9))
    checkout = created["checkout_url"]
    path = checkout.split("://", 1)[1].split("/", 1)[1]
    page = await other_client.get("/" + path)
    assert page.status_code == 200
    assert '<main id="app"' in page.text
    manage = created["manage_url"].split("://", 1)[1].split("/", 1)[1]
    assert (await other_client.get("/" + manage)).status_code == 200


async def test_the_service_worker_keeps_this_version(client: AsyncClient) -> None:
    """The worker is served from the root, with the current version written in, and is checked
    each time so a new release takes over."""
    page = (await client.get("/")).text
    version = page.split("/static/app.js?v=")[1].split('"')[0]
    worker = await client.get("/sw.js")
    assert worker.status_code == 200
    assert "javascript" in worker.headers["content-type"]
    assert worker.headers["cache-control"] == "no-cache"
    assert f'const VERSION = "{version}";' in worker.text


async def test_a_shared_link_shows_the_business_and_the_service(client: AsyncClient) -> None:
    """WhatsApp and the like read the page's title and description for the link's preview."""
    setup = await set_up_business(client)
    await client.patch("/api/business", json={"description": "Cortes <y> color"})
    page = (await client.get(f"/{setup['slug']}")).text
    assert "<title>Peluquería Doña Rosa · Turnos</title>" in page
    assert '<meta property="og:description" content="Cortes &lt;y&gt; color">' in page
    service = setup["service"]
    booking_page = (await client.get(f"/{setup['slug']}/reservar/{service['id']}")).text
    assert "<title>Corte · Peluquería Doña Rosa</title>" in booking_page
    assert "<title>Turnos</title>" in (await client.get("/nadie-aca")).text


async def test_the_page_for_businesses_is_served(client: AsyncClient) -> None:
    page = await client.get("/negocios")
    assert page.status_code == 200
    assert "Turnos para tu negocio" in page.text


async def test_the_panel_pages_are_served(client: AsyncClient) -> None:
    for path in (
        "/panel",
        "/panel/clientes",
        "/panel/reportes",
        "/panel/negocio",
        "/panel/caja",
        "/panel/espera",
        "/panel/equipo",
        "/panel/mensajes",
        "/panel/resenas",
        "/panel/productos",
        "/panel/promos",
        "/panel/actividad",
        "/panel/servicios",
        "/panel/mes",
        "/panel/clientes/1",
        "/panel/cuenta",
        "/panel/pantalla",
    ):
        assert (await client.get(path)).status_code == 200


async def test_the_business_s_public_pages_are_served(client: AsyncClient) -> None:
    for path in (
        "/peluqueria-demo/resenas",
        "/peluqueria-demo/privacidad",
        "/peluqueria-demo/llegue",
        "/peluqueria-demo/gift-card",
    ):
        assert (await client.get(path)).status_code == 200
