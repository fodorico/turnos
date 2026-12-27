from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, set_up_business


async def test_the_service_tells_the_customer_what_to_know(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service = setup["service"]
    saved = await client.patch(
        f"/api/services/{service['id']}", json={"customer_note": " Vení con el pelo seco. "}
    )
    assert saved.status_code == 200, saved.text
    assert saved.json()["customer_note"] == "Vení con el pelo seco."
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["services"][0]["customer_note"] == "Vení con el pelo seco."
    mine = await book(other_client, setup, at(a_week_ahead(), 9))
    assert mine["customer_note"] == "Vení con el pelo seco."
    seen = (await other_client.get(f"/api/public/bookings/{mine['manage_token']}")).json()
    assert seen["customer_note"] == "Vení con el pelo seco."
    outbox = (await client.get("/api/notifications")).json()
    reminder = next(item for item in outbox if item["kind"] == "reminder")
    assert reminder["body"].endswith("Tené en cuenta: Vení con el pelo seco.")
    copy = (await client.post(f"/api/services/{service['id']}/duplicate")).json()
    assert copy["customer_note"] == "Vení con el pelo seco."
    too_long = await client.patch(
        f"/api/services/{service['id']}", json={"customer_note": "x" * 501}
    )
    assert too_long.status_code == 422
