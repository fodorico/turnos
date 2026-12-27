"""The business's questions and answers, on its page and for search engines."""

import json
import re

from httpx import AsyncClient

from tests.helpers import set_up_business

FAQ = [
    {"question": "¿Hay estacionamiento?", "answer": "Sí, en la esquina."},
    {"question": "¿Aceptan tarjeta?", "answer": "Débito y crédito."},
]


async def test_the_business_answers_common_questions(
    client: AsyncClient, other_client: AsyncClient
) -> None:
    setup = await set_up_business(client)
    saved = await client.patch("/api/business", json={"faq": FAQ})
    assert saved.status_code == 200, saved.text
    assert saved.json()["faq"] == FAQ
    page = (await other_client.get(f"/api/public/businesses/{setup['slug']}")).json()
    assert page["faq"] == FAQ
    html = (await other_client.get(f"/{setup['slug']}")).text
    blocks = [
        json.loads(b)
        for b in re.findall(r'<script type="application/ld\+json">(.*?)</script>', html)
    ]
    faq_page = next(b for b in blocks if b["@type"] == "FAQPage")
    assert faq_page["mainEntity"][0]["name"] == "¿Hay estacionamiento?"
    cleared = await client.patch("/api/business", json={"faq": []})
    assert cleared.json()["faq"] == []


async def test_at_most_fifteen_questions_and_none_empty(client: AsyncClient) -> None:
    await set_up_business(client)
    many = [{"question": f"¿{n}?", "answer": "Sí."} for n in range(16)]
    assert (await client.patch("/api/business", json={"faq": many})).status_code == 422
    empty = [{"question": " ", "answer": "Sí."}]
    assert (await client.patch("/api/business", json={"faq": empty})).status_code == 422
