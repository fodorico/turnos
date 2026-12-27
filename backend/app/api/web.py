"""The customers' booking web: one page that the browser script fills in from /api/public.

It is served here, by the same server, so the links sent to customers (their booking, the
deposit's checkout, the waitlist) work wherever the server runs."""

import hashlib
import html
from pathlib import Path

from fastapi import APIRouter
from fastapi.responses import FileResponse, HTMLResponse
from fastapi.staticfiles import StaticFiles
from sqlalchemy import select
from starlette.responses import Response
from starlette.types import Scope

from app.auth import DbSession
from app.models import Business, Service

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

# The page can't be framed by another site, and runs only its own script.
HEADERS = {
    "Content-Security-Policy": (
        "default-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; "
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


def _page(embed: bool = False, title: str | None = None, about: str = "") -> HTMLResponse:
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
            '<meta property="og:type" content="website">',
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


@router.get("/")
async def home() -> HTMLResponse:
    return _page()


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


@router.get("/{slug}/reservar/{service_id}")
async def book(slug: str, service_id: int, db: DbSession) -> HTMLResponse:
    title, about = await _business_meta(db, slug, service_id)
    return _page(title=title, about=about)


@router.get("/{slug}")
async def business(slug: str, db: DbSession) -> HTMLResponse:
    title, about = await _business_meta(db, slug)
    return _page(title=title, about=about)
