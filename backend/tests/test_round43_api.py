from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_video_link_only_phone_and_company(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service_id = setup["service"]["id"]
    saved = await client.patch(
        f"/api/services/{service_id}",
        json={"video_url": "https://video.example.com/corte", "unlisted": True},
    )
    assert saved.json()["unlisted"] is True
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["video_url"] == "https://video.example.com/corte"
    assert page["services"][0]["unlisted"] is True
    bad = await client.patch(f"/api/services/{service_id}", json={"video_url": "http://x.com"})
    assert bad.status_code == 422
    pro = await client.patch(
        f"/api/resources/{setup['resource_id']}", json={"phone": "+54 9 11 4444-0000"}
    )
    assert pro.json()["phone"] == "+54 9 11 4444-0000"
    assert "phone" not in page["services"][0]["resources"][0]
    await book(other_client, setup, at(a_week_ahead(), 9))
    ana = (await client.get("/api/customers")).json()[0]
    edited = await client.patch(f"/api/customers/{ana['id']}", json={"company": "Acme SA"})
    assert edited.json()["company"] == "Acme SA"
    csv = await client.get("/api/customers/export.csv")
    assert "empresa" in csv.text.splitlines()[0] and "Acme SA" in csv.text


async def test_favorite_service_and_hour_grid(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
    ana = (await client.get("/api/customers")).json()[0]
    detail = (await client.get(f"/api/customers/{ana['id']}")).json()
    assert detail["favorite_service_name"] == "Corte"
    year = a_week_ahead().year
    report = (
        await client.get("/api/reports", params={"from": f"{year}-01-01", "to": f"{year}-12-31"})
    ).json()
    assert sum(cell["bookings"] for cell in report["hour_grid"]) == 1
