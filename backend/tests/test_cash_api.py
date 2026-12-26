from datetime import datetime

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, customer, set_up_business

STAFF = {"email": "julian@example.com", "full_name": "Julián", "password": "correct horse battery"}


def pay_reference(booking: dict[str, object]) -> str:
    url = str(booking["checkout_url"])
    return url.split("/pagar/")[1].split("?")[0]


async def test_the_rest_is_paid_at_the_business_and_the_day_adds_up(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    url = f"/api/public/businesses/{setup['slug']}"
    booked = (
        await other_client.post(
            f"{url}/bookings",
            json={
                "service_id": setup["service"]["id"],
                "starts_at": at(a_week_ahead(), 10),
                "customer": customer(),
            },
        )
    ).json()
    await other_client.post(f"/api/payments/mock/{pay_reference(booked)}", json={"approved": True})
    token = booked["manage_token"]
    receipt = (await other_client.get(f"/api/public/bookings/{token}/receipt")).json()
    assert receipt["due_minor"] == 700_000
    day = a_week_ahead()
    listed = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    booking_id = listed[0]["id"]
    paid = await client.post(
        f"/api/bookings/{booking_id}/counter-payments",
        json={"method": "cash", "amount_minor": 500_000, "tip_minor": 50_000},
    )
    assert paid.status_code == 201, paid.text
    await client.post(
        f"/api/bookings/{booking_id}/counter-payments",
        json={"method": "transfer", "amount_minor": 200_000},
    )
    receipt = (await other_client.get(f"/api/public/bookings/{token}/receipt")).json()
    assert receipt["paid_here_minor"] == 700_000
    assert receipt["tips_minor"] == 50_000
    assert receipt["due_minor"] == 0
    assert [p["provider"] for p in receipt["payments"]] == ["mock", "cash", "transfer"]
    one = (await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})).json()
    assert one[0]["counter_paid_minor"] == 700_000
    today = datetime.now(TZ).date()
    cash = (await client.get("/api/cash", params={"day": str(today)})).json()
    assert cash["counter_minor"] == 700_000
    assert cash["tips_minor"] == 50_000
    assert cash["online_minor"] == 300_000
    assert cash["total_minor"] == 1_050_000
    assert {m["method"]: m["amount_minor"] for m in cash["methods"]} == {
        "cash": 500_000,
        "transfer": 200_000,
    }
    assert cash["resources"] == [
        {
            "resource_id": setup["resource_id"],
            "name": "Rosa",
            "amount_minor": 700_000,
            "tip_minor": 50_000,
        }
    ]
    # Staff can take payments but only the owner can undo one.
    await client.post("/api/staff", json=STAFF)
    await other_client.post(
        "/api/auth/login", json={"email": STAFF["email"], "password": STAFF["password"]}
    )
    taken = await other_client.post(
        f"/api/bookings/{booking_id}/counter-payments", json={"method": "card", "amount_minor": 1}
    )
    assert taken.status_code == 201
    refused = await other_client.delete(f"/api/counter-payments/{taken.json()['id']}")
    assert refused.status_code == 403
    assert (await client.delete(f"/api/counter-payments/{taken.json()['id']}")).status_code == 204
    after = (await client.get(f"/api/bookings/{booking_id}/counter-payments")).json()
    assert [p["method"] for p in after] == ["cash", "transfer"]
    nothing = await client.post(
        f"/api/bookings/{booking_id}/counter-payments", json={"method": "cash", "amount_minor": 0}
    )
    assert nothing.status_code == 422


async def test_a_cancelled_booking_takes_no_payment(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    created = (
        await client.post(
            "/api/bookings",
            json={
                "service_id": setup["service"]["id"],
                "resource_id": setup["resource_id"],
                "starts_at": at(a_week_ahead(), 9),
                "customer": customer(),
            },
        )
    ).json()
    await client.post(f"/api/bookings/{created['id']}/status", json={"status": "cancelled"})
    refused = await client.post(
        f"/api/bookings/{created['id']}/counter-payments",
        json={"method": "cash", "amount_minor": 100},
    )
    assert refused.status_code == 409
    assert refused.json()["detail"] == "cancelled"
