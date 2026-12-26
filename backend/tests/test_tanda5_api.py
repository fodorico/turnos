from datetime import datetime, timedelta

from httpx import AsyncClient

from tests.helpers import TZ, a_week_ahead, at, book, customer, set_up_business


async def test_a_weekly_series_books_the_same_time_and_skips_taken_ones(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    # Someone already has the third week's time.
    await book(other_client, setup, at(day + timedelta(weeks=2), 10))
    response = await client.post(
        "/api/bookings/recurring",
        json={
            "service_id": setup["service"]["id"],
            "resource_id": setup["resource_id"],
            "starts_at": at(day, 10),
            "customer": customer(full_name="Bruno", phone="1155550002"),
            "count": 4,
        },
    )
    assert response.status_code == 201, response.text
    series = response.json()
    assert len(series["created"]) == 3
    assert [datetime.fromisoformat(s).astimezone(TZ).hour for s in series["skipped"]] == [10]
    starts = [datetime.fromisoformat(b["starts_at"]).astimezone(TZ) for b in series["created"]]
    assert all(start.hour == 10 for start in starts)
    assert {b["series_id"] for b in series["created"]} == {series["series_id"]}
    outbox = (await client.get("/api/notifications")).json()
    bruno = [m for m in outbox if m["customer_name"] == "Bruno"]
    assert [m["kind"] for m in bruno].count("booked") == 1
    assert [m["kind"] for m in bruno].count("reminder") == 3

    second = series["created"][1]["id"]
    cancelled = await client.post(f"/api/bookings/{second}/series/cancel")
    assert cancelled.json() == {"cancelled": 2}
    first = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert [b["status"] for b in first if b["series_id"]] == ["confirmed"]


async def test_cancelling_a_series_needs_one(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    [item] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    response = await client.post(f"/api/bookings/{item['id']}/series/cancel")
    assert response.status_code == 409
    assert response.json()["detail"] == "not_in_series"


async def test_the_customer_gets_their_booking_as_a_calendar_file(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"address": "Av. Siempre Viva 742, CABA"})
    created = await book(other_client, setup, at(a_week_ahead(), 9))
    response = await other_client.get(
        f"/api/public/bookings/{created['manage_token']}/calendar.ics"
    )
    assert response.status_code == 200
    assert response.headers["content-type"].startswith("text/calendar")
    assert "SUMMARY:Corte en Peluquería Doña Rosa" in response.text
    assert "LOCATION:Av. Siempre Viva 742\\, CABA" in response.text
    assert (
        await other_client.get("/api/public/bookings/nope-nope-nope-nope/calendar.ics")
    ).status_code == 404


async def test_the_business_has_a_qr_code_of_its_page(client: AsyncClient) -> None:
    setup = await set_up_business(client)
    response = await client.get(f"/api/public/businesses/{setup['slug']}/qr.svg")
    assert response.status_code == 200
    assert response.headers["content-type"].startswith("image/svg+xml")
    assert response.text.startswith("<svg")


async def test_only_the_widget_can_be_framed_and_the_web_can_be_installed(
    client: AsyncClient,
) -> None:
    widget = await client.get("/embed/peluqueria")
    assert "frame-ancestors *" in widget.headers["content-security-policy"]
    assert (
        "frame-ancestors *"
        in (await client.get("/embed/peluqueria/reservar/1")).headers["content-security-policy"]
    )
    for path in ("/peluqueria", "/turno/abc", "/pagar/abc", "/peluqueria/afiche"):
        assert (
            "frame-ancestors 'none'" in (await client.get(path)).headers["content-security-policy"]
        )
    manifest = await client.get("/manifest.webmanifest")
    assert manifest.json()["start_url"] == "/mis-turnos"
    assert (await client.get("/static/icon.svg")).status_code == 200
