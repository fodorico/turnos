from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


def pay_reference(url: str) -> str:
    return url.split("/pagar/")[1].split("?")[0]


async def test_the_rest_is_paid_online_after_the_deposit(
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
    token = booked["manage_token"]
    assert booked["can_pay_rest"] is False
    await other_client.post(
        f"/api/payments/mock/{pay_reference(booked['checkout_url'])}", json={"approved": True}
    )
    view = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert view["rest_due_minor"] == 700_000
    # Only where the business takes whole payments online.
    assert view["can_pay_rest"] is False
    off = await other_client.post(f"/api/public/bookings/{token}/pay-rest")
    assert off.status_code == 409
    assert off.json()["detail"] == "nothing_due"
    await client.patch("/api/business", json={"allow_full_payment": True})
    view = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert view["can_pay_rest"] is True
    asked = await other_client.post(f"/api/public/bookings/{token}/pay-rest")
    assert asked.status_code == 200, asked.text
    rest_url = asked.json()["rest_checkout_url"]
    assert "/pagar/" in rest_url
    # The deposit's own link is no longer pending, so it doesn't show as the rest's.
    assert asked.json()["checkout_url"] is None
    reference = pay_reference(rest_url)
    checkout = (await other_client.get(f"/api/payments/mock/{reference}")).json()
    assert checkout["rest"] is True
    assert checkout["amount_minor"] == 700_000
    await other_client.post(f"/api/payments/mock/{reference}", json={"approved": True})
    view = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert view["status"] == "confirmed"
    assert view["rest_due_minor"] == 0
    assert view["can_pay_rest"] is False
    receipt = (await other_client.get(f"/api/public/bookings/{token}/receipt")).json()
    assert receipt["paid_online_minor"] == 1_000_000
    assert receipt["due_minor"] == 0
    again = await other_client.post(f"/api/public/bookings/{token}/pay-rest")
    assert again.status_code == 409


async def test_a_payment_at_the_business_lowers_the_rest(client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"allow_full_payment": True})
    url = f"/api/public/businesses/{setup['slug']}"
    booked = (
        await client.post(
            f"{url}/bookings",
            json={
                "service_id": setup["service"]["id"],
                "starts_at": at(a_week_ahead(), 9),
                "customer": customer(),
            },
        )
    ).json()
    assert booked["status"] == "confirmed"
    assert booked["rest_due_minor"] == 1_000_000
    assert booked["can_pay_rest"] is True
    day = a_week_ahead()
    listed = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(
        f"/api/bookings/{listed[0]['id']}/counter-payments",
        json={"method": "cash", "amount_minor": 400_000},
    )
    view = (await client.get(f"/api/public/bookings/{booked['manage_token']}")).json()
    assert view["rest_due_minor"] == 600_000
