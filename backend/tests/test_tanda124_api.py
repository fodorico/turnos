"""Tanda 124: the "help me choose" guide and the visit's before and after pictures."""

from httpx import AsyncClient

from tests.helpers import a_week_ahead, at
from tests.test_tanda112_api import PNG
from tests.test_tanda121_api import panel_id
from tests.test_tanda122_api import body, free


async def test_the_guide_points_to_services_on_the_page(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await free(client)
    sid = setup["service"]["id"]
    other = await client.post(
        "/api/services",
        json={
            "name": "Oculto",
            "duration_minutes": 30,
            "price_minor": 100000,
            "deposit_kind": "none",
            "deposit_value": 0,
            "resource_ids": setup["service"]["resource_ids"],
            "online": False,
        },
    )
    assert other.status_code == 201, other.text
    hidden = other.json()["id"]
    unknown = await client.patch(
        "/api/business",
        json={
            "finder": [
                {
                    "question": "¿Qué buscás?",
                    "answers": [
                        {"label": "Jugar", "service_ids": [sid]},
                        {"label": "Otra", "service_ids": [999999]},
                    ],
                }
            ]
        },
    )
    assert unknown.json()["detail"] == "service_not_found"
    steps = [
        {
            "question": "¿Qué buscás?",
            "answers": [
                {"label": "Jugar", "service_ids": [sid]},
                {"label": "Aprender", "service_ids": [sid, hidden]},
            ],
        },
        {
            "question": "¿Algo escondido?",
            "answers": [
                {"label": "Sí", "service_ids": [hidden]},
                {"label": "No", "service_ids": [sid]},
            ],
        },
    ]
    saved = await client.patch("/api/business", json={"finder": steps})
    assert saved.status_code == 200, saved.text
    assert len(saved.json()["finder"]) == 2
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    # The hidden service isn't on the page: the second question keeps one answer and goes.
    assert [s["question"] for s in page["finder"]] == ["¿Qué buscás?"]
    assert page["finder"][0]["answers"][1]["service_ids"] == [sid]
    off = await client.patch("/api/business", json={"finder": []})
    assert off.json()["finder"] == []


async def test_before_and_after_pictures(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await free(client)
    made = (
        await other_client.post(
            f"/api/public/businesses/{setup['slug']}/bookings",
            json=body(setup, at(a_week_ahead(), 9)),
        )
    ).json()
    bid = await panel_id(client, made)
    bad = await client.post(
        f"/api/bookings/{bid}/photos",
        json={"kind": "after", "content_type": "image/png", "data": "bm90IGEgcGljdHVyZQ=="},
    )
    assert bad.json()["detail"] == "invalid_photo"
    before = await client.post(
        f"/api/bookings/{bid}/photos",
        json={"kind": "before", "content_type": "image/png", "data": PNG},
    )
    assert before.status_code == 201, before.text
    after = await client.post(
        f"/api/bookings/{bid}/photos",
        json={"kind": "after", "content_type": "image/png", "data": PNG},
    )
    token = made["manage_token"]
    view = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert [p["kind"] for p in view["visit_photos"]] == ["before", "after"]
    picture = await other_client.get(f"/api/public/bookings/{token}/photos/{after.json()['id']}")
    assert picture.status_code == 200 and picture.headers["content-type"] == "image/png"
    # The customer's own reference pictures still have their own room.
    own = await other_client.post(
        f"/api/public/bookings/{token}/photos",
        json={"kind": "reference", "content_type": "image/png", "data": PNG},
    )
    assert own.status_code == 201, own.text
    assert (await client.delete(f"/api/photos/{before.json()['id']}")).status_code == 204
    view = (await other_client.get(f"/api/public/bookings/{token}")).json()
    assert [p["kind"] for p in view["visit_photos"]] == ["after"]
    for _ in range(5):
        await client.post(
            f"/api/bookings/{bid}/photos",
            json={"kind": "after", "content_type": "image/png", "data": PNG},
        )
    full = await client.post(
        f"/api/bookings/{bid}/photos",
        json={"kind": "after", "content_type": "image/png", "data": PNG},
    )
    assert full.json()["detail"] == "too_many_photos"
