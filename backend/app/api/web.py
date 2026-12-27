"""The customers' booking web: one page that the browser script fills in from /api/public.

It is served here, by the same server, so the links sent to customers (their booking, the
deposit's checkout, the waitlist) work wherever the server runs."""

import hashlib
from pathlib import Path

from fastapi import APIRouter
from fastapi.responses import FileResponse, HTMLResponse
from fastapi.staticfiles import StaticFiles
from starlette.responses import Response
from starlette.types import Scope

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


def _page(embed: bool = False) -> HTMLResponse:
    # The page itself is checked each time, so it always points at the latest script.
    headers = {**(EMBED_HEADERS if embed else HEADERS), "Cache-Control": "no-cache"}
    return HTMLResponse(INDEX, headers=headers)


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
async def book(slug: str, service_id: int) -> HTMLResponse:
    return _page()


@router.get("/{slug}")
async def business(slug: str) -> HTMLResponse:
    return _page()
