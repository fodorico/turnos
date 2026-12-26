"""The customers' booking web: one page that the browser script fills in from /api/public.

It is served here, by the same server, so the links sent to customers (their booking, the
deposit's checkout, the waitlist) work wherever the server runs."""

from pathlib import Path

from fastapi import APIRouter
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles

WEB_DIR = Path(__file__).resolve().parent.parent / "web"

router = APIRouter(include_in_schema=False)
static_files = StaticFiles(directory=WEB_DIR)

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


def _page(embed: bool = False) -> FileResponse:
    return FileResponse(
        WEB_DIR / "index.html", media_type="text/html", headers=EMBED_HEADERS if embed else HEADERS
    )


@router.get("/manifest.webmanifest")
async def manifest() -> FileResponse:
    return FileResponse(WEB_DIR / "manifest.webmanifest", media_type="application/manifest+json")


@router.get("/embed/{slug}")
async def embed(slug: str) -> FileResponse:
    return _page(embed=True)


@router.get("/embed/{slug}/reservar/{service_id}")
async def embed_book(slug: str, service_id: int) -> FileResponse:
    return _page(embed=True)


@router.get("/{slug}/afiche")
async def poster(slug: str) -> FileResponse:
    return _page()


@router.get("/")
async def home() -> FileResponse:
    return _page()


@router.get("/mis-turnos")
async def my_bookings() -> FileResponse:
    return _page()


@router.get("/turno/{token}")
async def booking(token: str) -> FileResponse:
    return _page()


@router.get("/turno/{token}/comprobante")
async def receipt(token: str) -> FileResponse:
    return _page()


@router.get("/pagar/{reference}")
async def pay(reference: str) -> FileResponse:
    return _page()


@router.get("/{slug}/reservar/{service_id}")
async def book(slug: str, service_id: int) -> FileResponse:
    return _page()


@router.get("/{slug}")
async def business(slug: str) -> FileResponse:
    return _page()
