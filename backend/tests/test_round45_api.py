from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_parallel_limit_keywords_and_archived(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    second = (
        await client.post("/api/resources", json={"name": "Luis", "kind": "Profesional"})
    ).json()
    hours = [{"weekday": day, "starts": "09:00", "ends": "13:00"} for day in range(7)]
    await client.put(f"/api/resources/{second['id']}/hours", json={"hours": hours})
    service_id = setup["service"]["id"]
    await client.patch(
        f"/api/services/{service_id}",
        json={"resource_ids": [setup["resource_id"], second["id"]], "keywords": "pelo tijera"},
    )
    day = a_week_ahead()

    async def starts() -> list[str]:
        slots = (
            await other_client.get(
                f"/api/public/businesses/{setup['slug']}/availability",
                params={"service_id": service_id, "day": str(day)},
            )
        ).json()["slots"]
        return [s["starts_at"] for s in slots]

    made = await book(other_client, setup, at(day, 9))
    assert any(s.startswith(made["starts_at"][:16]) for s in await starts())
    await client.patch("/api/business", json={"max_parallel": 1})
    assert not any(s.startswith(made["starts_at"][:16]) for s in await starts())
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["keywords"] == "pelo tijera"
    ana = (await client.get("/api/customers")).json()[0]
    await client.patch(f"/api/customers/{ana['id']}", json={"archived": True})
    assert (await client.get("/api/customers")).json() == []
    kept = (await client.get("/api/customers", params={"archived": True})).json()
    assert [c["id"] for c in kept] == [ana["id"]]


async def test_goal_per_professional_repeat_and_review_order(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        f"/api/resources/{setup['resource_id']}", json={"monthly_goal_minor": 5_000_000}
    )
    day = a_week_ahead()
    tokens = []
    for hour in (9, 11):
        made = await book(other_client, setup, at(day, hour))
        found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
        await client.post(f"/api/bookings/{found[0]['id']}/status", json={"status": "completed"})
        tokens.append(made["manage_token"])
    for token, rating in zip(tokens, (2, 5), strict=True):
        await other_client.post(f"/api/public/bookings/{token}/review", json={"rating": rating})
    span = {"from": str(day), "to": str(day)}
    report = (await client.get("/api/reports", params=span)).json()
    assert report["repeat_customers"] == 1
    assert report["resources"][0]["goal_minor"] == 5_000_000
    assert report["resources"][0]["revenue_per_hour_minor"] == 1_000_000
    url = f"/api/public/businesses/{setup['slug']}/reviews"
    best = (await other_client.get(url, params={"sort": "best"})).json()
    assert [r["rating"] for r in best["reviews"]] == [5, 2]
    low = (await other_client.get(url, params={"stars": 2})).json()
    assert [r["rating"] for r in low["reviews"]] == [2]
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    pro = page["services"][0]["resources"][0]
    assert pro["rating_count"] == 2 and pro["rating_average"] == 3.5
