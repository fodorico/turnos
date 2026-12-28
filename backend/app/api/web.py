"""The customers' booking web: one page that the browser script fills in from /api/public.

It is served here, by the same server, so the links sent to customers (their booking, the
deposit's checkout, the waitlist) work wherever the server runs."""

import hashlib
import html
import json
from pathlib import Path

from fastapi import APIRouter, HTTPException
from fastapi.responses import FileResponse, HTMLResponse, PlainTextResponse
from fastapi.staticfiles import StaticFiles
from sqlalchemy import select
from starlette.responses import Response
from starlette.types import Scope

from app.api.public import get_public_business
from app.auth import AppSettings, DbSession
from app.models import Business, Service
from app.schemas import PublicBusinessRead

WEB_DIR = Path(__file__).resolve().parent.parent / "web"

router = APIRouter(include_in_schema=False)

# The script and the styles, named by what they hold: the page asks for app.js?v=<hash>, so a
# browser keeps them for a year and a new version is a new address.
VERSION = hashlib.sha256(
    (WEB_DIR / "app.js").read_bytes() + (WEB_DIR / "style.css").read_bytes()
).hexdigest()[:12]
INDEX = (
    (WEB_DIR / "index.html")
    .read_text(encoding="utf-8")
    .replace('src="/static/app.js"', f'src="/static/app.js?v={VERSION}"')
    .replace('href="/static/style.css"', f'href="/static/style.css?v={VERSION}"')
)
FOREVER = "public, max-age=31536000, immutable"


class WebFiles(StaticFiles):
    """The web's files: kept for a year when asked for by version, and checked each time
    otherwise (the browser asks again and gets a 304 when nothing changed)."""

    async def get_response(self, path: str, scope: Scope) -> Response:
        response = await super().get_response(path, scope)
        versioned = b"v=" in scope.get("query_string", b"")
        response.headers["Cache-Control"] = FOREVER if versioned else "no-cache"
        return response


static_files = WebFiles(directory=WEB_DIR)

# The page can't be framed by another site, and runs only its own script. Pictures can come
# from any https address: a business's cover is one it put online.
HEADERS = {
    "Content-Security-Policy": (
        "default-src 'self'; img-src 'self' data: https:; style-src 'self'; script-src 'self'; "
        "frame-ancestors 'none'; base-uri 'none'; form-action 'self'"
    ),
    "X-Content-Type-Options": "nosniff",
    "Referrer-Policy": "no-referrer",
}


# The widget other sites put in an iframe: the same page, which any site may frame.
EMBED_HEADERS = {
    **HEADERS,
    "Content-Security-Policy": HEADERS["Content-Security-Policy"].replace(
        "frame-ancestors 'none'", "frame-ancestors *"
    ),
}


DAYS = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]


def structured_data(page: PublicBusinessRead, url: str) -> dict[str, object]:
    """What search engines read about the business (schema.org LocalBusiness): who it is, where,
    when it attends, its stars and what it offers."""
    data: dict[str, object] = {
        "@context": "https://schema.org",
        "@type": "LocalBusiness",
        "name": page.name,
        "url": url,
    }
    if page.description:
        data["description"] = page.description
    if page.address:
        data["address"] = page.address
    if page.phone:
        data["telephone"] = page.phone
    if page.opening_hours:
        data["openingHoursSpecification"] = [
            {
                "@type": "OpeningHoursSpecification",
                "dayOfWeek": f"https://schema.org/{DAYS[hours.weekday]}",
                "opens": hours.starts.strftime("%H:%M"),
                "closes": hours.ends.strftime("%H:%M"),
            }
            for hours in page.opening_hours
        ]
    if page.rating_count and page.rating_average is not None:
        data["aggregateRating"] = {
            "@type": "AggregateRating",
            "ratingValue": round(page.rating_average, 1),
            "reviewCount": page.rating_count,
        }
    priced = [service for service in page.services if service.price_minor > 0][:20]
    if priced:
        data["makesOffer"] = [
            {
                "@type": "Offer",
                "name": service.name,
                "price": f"{service.price_minor / 100:.2f}",
                "priceCurrency": page.currency,
            }
            for service in priced
        ]
    return data


def faq_data(page: PublicBusinessRead) -> dict[str, object] | None:
    """The business's questions and answers as schema.org FAQPage, or none."""
    if not page.faq:
        return None
    return {
        "@context": "https://schema.org",
        "@type": "FAQPage",
        "mainEntity": [
            {
                "@type": "Question",
                "name": item.question,
                "acceptedAnswer": {"@type": "Answer", "text": item.answer},
            }
            for item in page.faq
        ],
    }


def _json_ld(data: dict[str, object]) -> str:
    # A data block, not a script: the page's rules run no inline code, and "<" is escaped so the
    # business's own words can't close the tag.
    text = json.dumps(data, ensure_ascii=False).replace("<", "\\u003c")
    return f'<script type="application/ld+json">{text}</script>'


def _page(
    embed: bool = False,
    title: str | None = None,
    about: str = "",
    canonical: str = "",
    extra_head: str = "",
) -> HTMLResponse:
    # The page itself is checked each time, so it always points at the latest script.
    headers = {**(EMBED_HEADERS if embed else HEADERS), "Cache-Control": "no-cache"}
    page = INDEX
    if title:
        # What a link shows when it's shared (WhatsApp, Telegram, social): the business's name
        # and what it says about itself.
        shown, said = html.escape(title), html.escape(about[:200])
        page = page.replace(
            "<title>Turnos</title>",
            f"<title>{shown}</title>"
            f'<meta property="og:title" content="{shown}">'
            f'<meta property="og:description" content="{said}">'
            f'<meta name="description" content="{said}">'
            '<meta property="og:type" content="website">'
            + (
                f'<link rel="canonical" href="{html.escape(canonical)}">'
                f'<meta property="og:url" content="{html.escape(canonical)}">'
                if canonical
                else ""
            )
            + extra_head,
        )
    return HTMLResponse(page, headers=headers)


async def _business_meta(
    db: DbSession, slug: str, service_id: int | None = None
) -> tuple[str | None, str]:
    """The title and description for a business's page, or a service's on it."""
    business = await db.scalar(select(Business).where(Business.slug == slug))
    if business is None:
        return None, ""
    if service_id is not None:
        service = await db.scalar(
            select(Service).where(Service.id == service_id, Service.business_id == business.id)
        )
        if service is not None and service.is_active and service.online:
            return f"{service.name} · {business.name}", service.description or business.description
    return f"{business.name} · Turnos", business.description or "Reservá tu turno online."


@router.get("/sw.js")
async def service_worker() -> Response:
    """The service worker, from the root so it covers every page, with the version written in."""
    script = (WEB_DIR / "sw.js").read_text(encoding="utf-8").replace("__VERSION__", VERSION)
    return Response(
        script,
        media_type="text/javascript",
        headers={"Cache-Control": "no-cache", "X-Content-Type-Options": "nosniff"},
    )


@router.get("/manifest.webmanifest")
async def manifest() -> FileResponse:
    return FileResponse(WEB_DIR / "manifest.webmanifest", media_type="application/manifest+json")


@router.get("/embed/{slug}")
async def embed(slug: str) -> HTMLResponse:
    return _page(embed=True)


@router.get("/embed/{slug}/reservar/{service_id}")
async def embed_book(slug: str, service_id: int) -> HTMLResponse:
    return _page(embed=True)


@router.get("/{slug}/afiche")
async def poster(slug: str) -> HTMLResponse:
    return _page()


@router.get("/{slug}/resenas")
async def all_reviews(slug: str) -> HTMLResponse:
    return _page()


@router.get("/{slug}/privacidad")
async def privacy(slug: str) -> HTMLResponse:
    """How the business uses its customers' data, in its own words."""
    return _page()


@router.get("/{slug}/llegue")
async def door(slug: str) -> HTMLResponse:
    """The screen at the door, where customers say they arrived."""
    return _page()


@router.get("/{slug}/gift-card")
async def gift_card_balance(slug: str) -> HTMLResponse:
    """Where whoever has a gift card's code sees what it has left."""
    return _page()


@router.get("/{slug}/precios")
async def price_list(slug: str) -> HTMLResponse:
    """The business's prices, to share or print."""
    return _page()


@router.get("/explorar")
async def explore_page() -> HTMLResponse:
    return _page()


@router.get("/fila/{token}")
async def queue_place_page(token: str) -> HTMLResponse:
    return _page()


@router.get("/encuesta/{code}")
async def poll_page(code: str) -> HTMLResponse:
    return _page()


@router.get("/cobro/{code}")
async def pay_link_page(code: str) -> HTMLResponse:
    return _page()


@router.get("/formulario/{token}")
async def form_page(token: str) -> HTMLResponse:
    return _page()


@router.get("/presupuesto/{code}")
async def quote_page(code: str) -> HTMLResponse:
    return _page()


@router.get("/{slug}/fila")
async def queue_page(slug: str) -> HTMLResponse:
    return _page()


@router.get("/{slug}/kiosco")
async def kiosk_page(slug: str) -> HTMLResponse:
    return _page()


@router.get("/{slug}/regalar")
async def gift_page(slug: str) -> HTMLResponse:
    return _page()


@router.get("/{slug}/mi-cuenta")
async def portal_page(slug: str) -> HTMLResponse:
    return _page()


@router.get("/{slug}/bono/{package_id}")
async def package_page(slug: str, package_id: int) -> HTMLResponse:
    return _page()


@router.get("/")
async def home() -> HTMLResponse:
    return _page()


@router.get("/panel")
async def panel() -> HTMLResponse:
    """The business's own panel: sign in and the day's agenda."""
    return _page()


@router.get("/panel/clientes")
async def panel_customers() -> HTMLResponse:
    return _page()


@router.get("/panel/reportes")
async def panel_reports() -> HTMLResponse:
    return _page()


@router.get("/panel/negocio")
async def panel_business() -> HTMLResponse:
    return _page()


@router.get("/panel/caja")
async def panel_cash() -> HTMLResponse:
    return _page()


@router.get("/panel/espera")
async def panel_waitlist() -> HTMLResponse:
    return _page()


@router.get("/panel/equipo")
async def panel_team() -> HTMLResponse:
    return _page()


@router.get("/panel/mensajes")
async def panel_messages() -> HTMLResponse:
    return _page()


@router.get("/panel/resenas")
async def panel_reviews() -> HTMLResponse:
    return _page()


@router.get("/panel/productos")
async def panel_products() -> HTMLResponse:
    return _page()


@router.get("/panel/promos")
async def panel_promos() -> HTMLResponse:
    return _page()


@router.get("/panel/actividad")
async def panel_activity() -> HTMLResponse:
    return _page()


@router.get("/panel/servicios")
async def panel_services() -> HTMLResponse:
    return _page()


@router.get("/panel/fila")
async def panel_fila() -> HTMLResponse:
    return _page()


@router.get("/panel/encuestas")
async def panel_polls_page() -> HTMLResponse:
    return _page()


@router.get("/panel/stock")
async def panel_stock_page() -> HTMLResponse:
    return _page()


@router.get("/panel/automatizaciones")
async def panel_automations_page() -> HTMLResponse:
    return _page()


@router.get("/panel/formularios")
async def panel_forms_page() -> HTMLResponse:
    return _page()


@router.get("/panel/cobros")
async def panel_pay_links_page() -> HTMLResponse:
    return _page()


@router.get("/panel/checklist")
async def panel_checklist_page() -> HTMLResponse:
    return _page()


@router.get("/panel/sedes")
async def panel_locations_page() -> HTMLResponse:
    return _page()


@router.get("/panel/integraciones")
async def panel_integrations_page() -> HTMLResponse:
    return _page()


@router.get("/panel/presupuestos")
async def panel_presupuestos() -> HTMLResponse:
    return _page()


@router.get("/panel/fichaje")
async def panel_fichaje() -> HTMLResponse:
    return _page()


@router.get("/panel/membresias")
async def panel_membresias() -> HTMLResponse:
    return _page()


@router.get("/panel/clientes/{customer_id}")
async def panel_customer(customer_id: int) -> HTMLResponse:
    return _page()


@router.get("/panel/pantalla")
async def panel_screen() -> HTMLResponse:
    """Today's next bookings for a screen in the waiting room."""
    return _page()


@router.get("/panel/cuenta")
async def panel_account() -> HTMLResponse:
    return _page()


@router.get("/panel/mes")
async def panel_month() -> HTMLResponse:
    return _page()


@router.get("/negocios")
async def for_businesses() -> HTMLResponse:
    """What Turnos does, for business owners."""
    return _page(
        title="Turnos para tu negocio",
        about=(
            "Reservas online con seña, recordatorios y la agenda del día en el celular y "
            "la computadora."
        ),
    )


@router.get("/mis-turnos")
async def my_bookings() -> HTMLResponse:
    return _page()


@router.get("/turno/{token}")
async def booking(token: str) -> HTMLResponse:
    return _page()


@router.get("/turno/{token}/comprobante")
async def receipt(token: str) -> HTMLResponse:
    return _page()


@router.get("/pagar/{reference}")
async def pay(reference: str) -> HTMLResponse:
    return _page()


def _base(settings: AppSettings) -> str:
    return settings.public_web_url.rstrip("/")


@router.get("/robots.txt")
async def robots(settings: AppSettings) -> PlainTextResponse:
    """Search engines may read the businesses' pages, but not the customers' own bookings."""
    lines = [
        "User-agent: *",
        "Disallow: /turno/",
        "Disallow: /pagar/",
        "Disallow: /mis-turnos",
        "Disallow: /panel",
        "Disallow: /api/",
        "Disallow: /embed/",
        f"Sitemap: {_base(settings)}/sitemap.xml",
    ]
    return PlainTextResponse("\n".join(lines) + "\n")


@router.get("/sitemap.xml")
async def sitemap(db: DbSession, settings: AppSettings) -> Response:
    """Every business's page, for search engines."""
    slugs = await db.scalars(select(Business.slug).order_by(Business.id).limit(50_000))
    urls = "".join(
        f"<url><loc>{html.escape(f'{_base(settings)}/{slug}')}</loc></url>" for slug in slugs
    )
    body = (
        '<?xml version="1.0" encoding="UTF-8"?>'
        f'<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">{urls}</urlset>'
    )
    return Response(body, media_type="application/xml")


@router.get("/{slug}/reservar/{service_id}")
async def book(slug: str, service_id: int, db: DbSession, settings: AppSettings) -> HTMLResponse:
    title, about = await _business_meta(db, slug, service_id)
    return _page(
        title=title, about=about, canonical=f"{_base(settings)}/{slug}/reservar/{service_id}"
    )


@router.get("/{slug}")
async def business(slug: str, db: DbSession, settings: AppSettings) -> HTMLResponse:
    title, about = await _business_meta(db, slug)
    if title is None:
        return _page()
    url = f"{_base(settings)}/{slug}"
    try:
        page = await get_public_business(slug, db)
    except HTTPException:
        return _page(title=title, about=about, canonical=url)
    faq = faq_data(page)
    head = _json_ld(structured_data(page, url)) + (_json_ld(faq) if faq else "")
    return _page(title=title, about=about, canonical=url, extra_head=head)
