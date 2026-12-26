from datetime import datetime, timedelta

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_customers_who_accept_promotions_are_invited_back(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = (
        await client.patch(f"/api/services/{setup['service']['id']}", json={"rebook_days": 30})
    ).json()
    assert service["rebook_days"] == 30
    day = a_week_ahead()
    for hour, phone, name, yes in (
        (9, "1155550001", "Ana Gómez", True),
        (10, "1155550002", "Bruno Díaz", False),
    ):
        response = await other_client.post(
            f"/api/public/businesses/{setup['slug']}/bookings",
            json={
                "service_id": setup["service"]["id"],
                "starts_at": at(day, hour),
                "customer": customer(phone=phone, full_name=name, accepts_marketing=yes),
            },
        )
        assert response.status_code == 201, response.text
    listed = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    for booking in listed:
        await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "completed"})
    outbox = (await client.get("/api/notifications")).json()
    rebook = [m for m in outbox if m["kind"] == "rebook"]
    # Only Ana accepted promotions.
    assert [m["customer_name"] for m in rebook] == ["Ana Gómez"]
    [invite] = rebook
    assert invite["status"] == "scheduled"
    ana = next(b for b in listed if b["customer"]["full_name"] == "Ana Gómez")
    ends = datetime.fromisoformat(ana["ends_at"])
    assert datetime.fromisoformat(invite["send_at"]) >= ends + timedelta(days=30)
    assert "30 días" in invite["body"]
    assert f"/{setup['slug']}" in invite["body"]

    # Booking again takes the invitation back.
    again = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day + timedelta(days=1), 9),
            "customer": customer(phone="1155550001", full_name="Ana Gómez"),
        },
    )
    assert again.status_code == 201, again.text
    outbox = (await client.get("/api/notifications")).json()
    assert [m["status"] for m in outbox if m["kind"] == "rebook"] == ["cancelled"]


async def test_undoing_a_completed_visit_takes_the_invitation_back(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(f"/api/services/{setup['service']['id']}", json={"rebook_days": 15})
    day = a_week_ahead()
    await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 9),
            "customer": customer(accepts_marketing=True),
        },
    )
    [booking] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "completed"})
    await client.post(f"/api/bookings/{booking['id']}/status", json={"status": "no_show"})
    outbox = (await client.get("/api/notifications")).json()
    assert [m["status"] for m in outbox if m["kind"] == "rebook"] == ["cancelled"]
