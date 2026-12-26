from datetime import date, timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business

STAFF = {"email": "julian@example.com", "full_name": "Julián", "password": "correct horse battery"}


async def test_a_professional_sees_their_own_agenda(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    julian = (
        await client.post("/api/resources", json={"name": "Julián", "kind": "Barbero"})
    ).json()
    await client.patch(
        f"/api/services/{setup['service']['id']}",
        json={"resource_ids": [setup["resource_id"], julian["id"]]},
    )
    member = await client.post("/api/staff", json={**STAFF, "resource_id": julian["id"]})
    assert member.status_code == 201, member.text
    assert member.json()["resource_id"] == julian["id"]
    day = a_week_ahead()
    for resource_id, phone in ((setup["resource_id"], "1155550001"), (julian["id"], "1155550002")):
        response = await client.post(
            "/api/bookings",
            json={
                "service_id": setup["service"]["id"],
                "resource_id": resource_id,
                "starts_at": at(day, 10),
                "customer": customer(phone=phone),
            },
        )
        assert response.status_code == 201, response.text
    await other_client.post(
        "/api/auth/login", json={"email": STAFF["email"], "password": STAFF["password"]}
    )
    me = (await other_client.get("/api/auth/me")).json()
    assert me["resource_id"] == julian["id"]
    window = {"from": at(day, 0), "to": at(day, 23)}
    mine = (await other_client.get("/api/bookings", params={**window, "mine": "true"})).json()
    assert [b["resource"]["id"] for b in mine] == [julian["id"]]
    assert len((await other_client.get("/api/bookings", params=window)).json()) == 2
    # The owner has no resource linked yet.
    nothing = await client.get("/api/bookings", params={**window, "mine": "true"})
    assert nothing.status_code == 409
    assert nothing.json()["detail"] == "no_resource"
    owner = next(m for m in (await client.get("/api/staff")).json() if m["role"] == "owner")
    linked = await client.patch(
        f"/api/staff/{owner['id']}", json={"resource_id": setup["resource_id"]}
    )
    assert linked.status_code == 200, linked.text
    assert len((await client.get("/api/bookings", params={**window, "mine": "true"})).json()) == 1
    unlinked = await client.patch(f"/api/staff/{member.json()['id']}", json={"resource_id": None})
    assert unlinked.json()["resource_id"] is None
    assert unlinked.json()["is_active"] is True


async def test_the_report_shows_each_professionals_commission(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    updated = await client.patch(
        f"/api/resources/{setup['resource_id']}", json={"commission_percent": 40}
    )
    assert updated.json()["commission_percent"] == 40
    day = date.today() - timedelta(days=3)
    for hour, phone in ((10, "1155550001"), (11, "1155550002")):
        created = await client.post(
            "/api/bookings",
            json={
                "service_id": setup["service"]["id"],
                "resource_id": setup["resource_id"],
                "starts_at": at(day, hour),
                "customer": customer(phone=phone),
            },
        )
        await client.post(
            f"/api/bookings/{created.json()['id']}/status", json={"status": "completed"}
        )
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    [row] = [r for r in report["resources"] if r["resource_id"] == setup["resource_id"]]
    assert row["revenue_minor"] == 2_000_000
    assert row["commission_minor"] == 800_000


async def test_a_class_counts_its_time_once_in_occupancy(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    yoga = (
        await client.post(
            "/api/services",
            json={
                "name": "Yoga",
                "duration_minutes": 60,
                "price_minor": 100_000,
                "resource_ids": [setup["resource_id"]],
                "capacity": 5,
            },
        )
    ).json()
    day = date.today() + timedelta(days=2)
    for phone in ("1155550001", "1155550002", "1155550003"):
        await client.post(
            "/api/bookings",
            json={
                "service_id": yoga["id"],
                "resource_id": setup["resource_id"],
                "starts_at": at(day, 10),
                "customer": customer(phone=phone),
            },
        )
    report = (await client.get("/api/reports", params={"from": str(day), "to": str(day)})).json()
    [row] = [r for r in report["resources"] if r["resource_id"] == setup["resource_id"]]
    assert row["booked_minutes"] == 60
