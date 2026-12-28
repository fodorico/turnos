import re
import secrets
import unicodedata

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Business

# Addresses the web already uses: a business with one of these names couldn't be reached.
RESERVED = frozenset(
    {
        "api",
        "static",
        "embed",
        "turno",
        "pagar",
        "mis-turnos",
        "panel",
        "negocios",
        "admin",
        "docs",
        "redoc",
        "openapi",
        "health",
        "login",
        "ingresar",
        "robots",
        "sitemap",
        "manifest",
        "explorar",
        "fila",
        "presupuesto",
    }
)


def reserved(slug: str) -> bool:
    return slug in RESERVED


def slugify(name: str) -> str:
    """`Peluquería Doña Rosa` → `peluqueria-dona-rosa`."""
    ascii_name = unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode()
    slug = re.sub(r"[^a-z0-9]+", "-", ascii_name.lower()).strip("-")[:32].strip("-")
    return slug if len(slug) >= 3 else f"negocio-{slug}".strip("-")


async def free_slug(db: AsyncSession, name: str) -> str:
    """A slug made from `name` that no business has yet."""
    base = slugify(name)
    slug = base
    while (
        reserved(slug)
        or await db.scalar(select(Business.id).where(Business.slug == slug)) is not None
    ):
        slug = f"{base}-{secrets.token_hex(2)}"
    return slug
