from datetime import timedelta

from httpx import ASGITransport, AsyncClient

from app.main import create_app
from tests.conftest import settings_for
from tests.helpers import a_week_ahead, at, customer, set_up_business


async def test_a_bot_filling_the_hidden_field_is_refused(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    response = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(a_week_ahead(), 9),
            "customer": customer(),
            "website": "http://spam.example",
        },
    )
    assert response.status_code == 400
    assert response.json()["detail"] == "spam_suspected"


async def test_one_address_gets_so_many_bookings_a_window(
    database_url: str, clean_tables: None
) -> None:
    app = create_app(settings_for(database_url, public_bookings_per_window=2))
    async with (
        app.router.lifespan_context(app),
        AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as owner,
    ):
        setup = await set_up_business(owner, deposit_kind="none", deposit_value=0)
        day = a_week_ahead()

        async def book(hour: int) -> int:
            response = await owner.post(
                f"/api/public/businesses/{setup['slug']}/bookings",
                json={
                    "service_id": setup["service"]["id"],
                    "starts_at": at(day, hour),
                    "customer": customer(),
                },
            )
            return response.status_code

        assert [await book(9), await book(10)] == [201, 201]
        assert await book(11) == 429
        waitlist = await owner.post(
            f"/api/public/businesses/{setup['slug']}/waitlist",
            json={
                "service_id": setup["service"]["id"],
                "day": str(day + timedelta(days=1)),
                "customer": customer(),
            },
        )
        assert waitlist.status_code == 429
