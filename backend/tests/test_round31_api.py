from datetime import timedelta
from typing import Any

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business


def body(setup: dict[str, Any], starts_at: str, **fields: Any) -> dict[str, Any]:
    return {
        "service_id": setup["service"]["id"],
        "starts_at": starts_at,
        "customer": customer(),
        **fields,
    }


async def test_labels_arrive_early_and_reason_required(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(f"/api/services/{setup['service']['id']}", json={"arrive_early_minutes": 10})
    await client.patch("/api/business", json={"cancel_reason_required": True})
    made = await book(other_client, setup, at(a_week_ahead(), 9))
    assert made["arrive_early_minutes"] == 10
    outbox = (await client.get("/api/notifications")).json()
    assert any("llegar 10 minutos antes" in n["body"] for n in outbox)
    found = (await client.get("/api/bookings/search", params={"q": made["code"]})).json()
    labelled = await client.put(
        f"/api/bookings/{found[0]['id']}/labels", json={"labels": ["Control", "Control", "Rx"]}
    )
    assert labelled.json()["labels"] == ["Control", "Rx"]
    token = made["manage_token"]
    bare = await other_client.post(f"/api/public/bookings/{token}/cancel", json={})
    assert bare.json()["detail"] == "reason_required"
    why = await other_client.post(f"/api/public/bookings/{token}/cancel", json={"reason": "Viaje"})
    assert why.json()["status"] == "cancelled"


async def test_hidden_pick_books_whoever_is_free(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch("/api/business", json={"hide_resource_choice": True})
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["hide_resource_choice"] is True
    url = f"/api/public/businesses/{setup['slug']}/bookings"
    made = await other_client.post(
        url, json=body(setup, at(a_week_ahead(), 9), resource_id=setup["resource_id"] + 999)
    )
    assert made.status_code == 201, made.text


async def test_late_cancellations_count_as_no_shows(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await client.patch(
        "/api/business",
        json={
            "no_show_limit": 1,
            "no_show_rule": "block",
            "late_cancels_count": True,
            "cancel_until_hours": 0,
        },
    )
    from datetime import datetime

    from tests.helpers import TZ

    today = datetime.now(TZ).date()
    tomorrow = today + timedelta(days=1)
    made = await book(other_client, setup, at(tomorrow, 9))
    await other_client.post(f"/api/public/bookings/{made['manage_token']}/cancel", json={})
    again = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings", json=body(setup, at(a_week_ahead(), 9))
    )
    starts = datetime.fromisoformat(at(tomorrow, 9))
    if starts - datetime.now(TZ) < timedelta(hours=24):
        assert again.json()["detail"] == "too_many_no_shows"
    else:
        assert again.status_code == 201


async def test_report_days_stars_by_service_no_shows_by_professional_and_first_visit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    second = await book(other_client, setup, at(day, 10))
    ids = {
        b["code"]: b["id"]
        for b in (await client.get("/api/bookings/search", params={"q": "Ana"})).json()
    }
    await client.post(f"/api/bookings/{ids[first['code']]}/status", json={"status": "completed"})
    await client.post(f"/api/bookings/{ids[second['code']]}/status", json={"status": "no_show"})
    await other_client.post(
        f"/api/public/bookings/{first['manage_token']}/review", json={"rating": 5, "comment": ""}
    )
    today = (await client.get("/api/business")).json()
    assert today["slug"] == setup["slug"]
    span = {"from": str(day - timedelta(days=8)), "to": str(day)}
    report = (await client.get("/api/reports", params=span)).json()
    assert len(report["days"]) == 9
    assert report["days"][-1] == {"day": str(day), "bookings": 2, "revenue_minor": 1_000_000}
    assert report["services"][0]["rating_average"] == 5.0
    assert report["resources"][0]["no_shows"] == 1
    customers = (await client.get("/api/customers")).json()
    assert customers[0]["first_visit"] is not None
