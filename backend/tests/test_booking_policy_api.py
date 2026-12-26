from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_customers_accept_the_policy_to_book(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    policy = "Cancelá con 24 h.\nSi llegás 15 min tarde, perdés el turno."
    saved = (await client.patch("/api/business", json={"booking_policy": policy})).json()
    assert saved["booking_policy"] == policy
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["booking_policy"] == policy
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    body = {
        "service_id": setup["service"]["id"],
        "starts_at": at(a_week_ahead(), 9),
        "customer": customer(),
    }
    refused = await other_client.post(url, json=body)
    assert refused.status_code == 422
    assert refused.json()["detail"] == "policy_not_accepted"
    accepted = await other_client.post(url, json={**body, "accept_policy": True})
    assert accepted.status_code == 201, accepted.text
    day = a_week_ahead()
    [booking] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert booking["policy_accepted_at"] is not None


async def test_without_a_policy_nothing_is_asked(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["booking_policy"] == ""
    response = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead(), 9),
            "customer": customer(),
        },
    )
    assert response.status_code == 201
    day = a_week_ahead()
    [booking] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert booking["policy_accepted_at"] is None
