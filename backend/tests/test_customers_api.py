from httpx import AsyncClient

from tests.helpers import a_week_ahead, at, book, customer, set_up_business, sign_up


async def _customer_id(client: AsyncClient) -> int:
    [item] = (await client.get("/api/customers")).json()
    return int(item["id"])


async def test_the_customer_card_counts_visits_and_spend(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    day = a_week_ahead()
    await book(other_client, setup, at(day, 9))
    await book(other_client, setup, at(day, 11))
    bookings = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    await client.post(f"/api/bookings/{bookings[0]['id']}/status", json={"status": "completed"})
    await client.post(f"/api/bookings/{bookings[1]['id']}/status", json={"status": "no_show"})
    card = (await client.get(f"/api/customers/{await _customer_id(client)}")).json()
    assert card["bookings"] == 2
    assert card["completed"] == 1
    assert card["no_shows"] == 1
    assert card["spent_minor"] == 1_000_000
    assert len(card["history"]) == 2


async def test_notes_tags_and_search(client: AsyncClient, other_client: AsyncClient) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await book(other_client, setup, at(a_week_ahead(), 9))
    customer_id = await _customer_id(client)
    updated = await client.patch(
        f"/api/customers/{customer_id}", json={"notes": "Alérgica al tinte", "tags": ["VIP"]}
    )
    assert updated.json()["notes"] == "Alérgica al tinte"
    assert [
        c["id"] for c in (await client.get("/api/customers", params={"tag": "VIP"})).json()
    ] == [customer_id]
    assert (await client.get("/api/customers", params={"search": "5555"})).json()
    assert (await client.get("/api/customers", params={"search": "nadie"})).json() == []


async def test_a_blocked_customer_cant_book_and_a_trusted_one_pays_no_deposit(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    day = a_week_ahead()
    first = await book(other_client, setup, at(day, 9))
    assert first["deposit_minor"] == 300_000
    customer_id = await _customer_id(client)

    await client.patch(f"/api/customers/{customer_id}", json={"trusted": True})
    trusted = await book(other_client, setup, at(day, 11))
    assert trusted["status"] == "confirmed"
    assert trusted["deposit_minor"] == 0

    await client.patch(f"/api/customers/{customer_id}", json={"blocked": True})
    response = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings",
        json={
            "service_id": setup["service"]["id"],
            "starts_at": at(day, 12),
            "customer": customer(),
        },
    )
    assert response.status_code == 403
    assert response.json()["detail"] == "customer_blocked"


async def test_another_business_cant_see_the_customer(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    await book(other_client, setup, at(a_week_ahead(), 9))
    customer_id = await _customer_id(client)
    await sign_up(other_client, email="other@example.com")
    assert (await other_client.get(f"/api/customers/{customer_id}")).status_code == 404
    assert (await other_client.get("/api/customers")).json() == []


async def test_questions_are_asked_and_answers_reach_the_agenda(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client, deposit_kind="none", deposit_value=0)
    service_id = setup["service"]["id"]
    await client.patch(
        f"/api/services/{service_id}",
        json={
            "questions": [
                {"label": "¿Es tu primera vez?", "required": True},
                {"label": "¿Algo que debamos saber?"},
            ]
        },
    )
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert [q["label"] for q in page["services"][0]["questions"]] == [
        "¿Es tu primera vez?",
        "¿Algo que debamos saber?",
    ]
    day = a_week_ahead()
    body = {"service_id": service_id, "starts_at": at(day, 9), "customer": customer()}
    missing = await other_client.post(f"/api/public/businesses/{setup['slug']}/bookings", json=body)
    assert missing.status_code == 422
    assert missing.json()["detail"] == "missing_answer"
    ok = await other_client.post(
        f"/api/public/businesses/{setup['slug']}/bookings", json={**body, "answers": ["Sí"]}
    )
    assert ok.status_code == 201, ok.text
    [item] = (
        await client.get("/api/bookings", params={"from": at(day, 0), "to": at(day, 23)})
    ).json()
    assert item["answers"] == [
        {"question": "¿Es tu primera vez?", "answer": "Sí"},
        {"question": "¿Algo que debamos saber?", "answer": ""},
    ]
