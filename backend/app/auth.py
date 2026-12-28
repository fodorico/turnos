"""Sessions and the dependencies that protect panel endpoints."""

from datetime import UTC, datetime, timedelta
from typing import Annotated

from fastapi import Depends, HTTPException, Request, Response, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy import delete, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.config import Settings
from app.db import get_session
from app.models import Role, StaffMessage, User, UserSession
from app.security import hash_token, new_session_token

DbSession = Annotated[AsyncSession, Depends(get_session)]


def get_settings_from_app(request: Request) -> Settings:
    settings: Settings = request.app.state.settings
    return settings


AppSettings = Annotated[Settings, Depends(get_settings_from_app)]


async def create_session(
    db: AsyncSession, settings: Settings, user: User, device: str = ""
) -> tuple[str, datetime]:
    """Store a new session for `user`; returns its token and when it expires. Only the token's
    SHA-256 is stored, with the device it was opened from."""
    token = new_session_token()
    expires_at = datetime.now(UTC) + timedelta(hours=settings.session_ttl_hours)
    if device:
        known = await db.scalar(
            select(UserSession.id).where(UserSession.user_id == user.id).limit(1)
        )
        same = await db.scalar(
            select(UserSession.id)
            .where(UserSession.user_id == user.id, UserSession.device == device[:200])
            .limit(1)
        )
        if known is not None and same is None:
            # A sign-in from a device they never used: they hear of it (simulated email).
            db.add(
                StaffMessage(
                    business_id=user.business_id,
                    kind="new_device",
                    to=user.email,
                    body=f"Entraron a tu cuenta de Turnos desde un dispositivo nuevo: "
                    f"{device[:120]}. Si no fuiste vos, cambiá la contraseña y cerrá las otras "
                    f"sesiones desde Mi cuenta.",
                )
            )
    db.add(
        UserSession(
            user_id=user.id,
            token_hash=hash_token(token),
            expires_at=expires_at,
            device=device[:200],
        )
    )
    await db.commit()
    return token, expires_at


async def start_session(
    db: AsyncSession, response: Response, settings: Settings, user: User, device: str = ""
) -> None:
    """Start a browser session: the token goes in an httpOnly cookie."""
    token, _ = await create_session(db, settings, user, device)
    response.set_cookie(
        settings.session_cookie_name,
        token,
        max_age=settings.session_ttl_hours * 3600,
        httponly=True,
        secure=settings.cookie_secure,
        # Not sent on cross-site POSTs, which together with JSON-only endpoints blocks CSRF.
        samesite="lax",
        path="/",
    )


# Native clients send the same session token in an `Authorization: Bearer` header instead of a
# cookie. Browsers never add that header on their own, so it needs no CSRF protection.
_bearer = HTTPBearer(auto_error=False, description="Session token from /api/auth/token")
BearerCredentials = Annotated[HTTPAuthorizationCredentials | None, Depends(_bearer)]


def session_token(
    request: Request, settings: Settings, bearer: HTTPAuthorizationCredentials | None
) -> str | None:
    """The request's session token: the Bearer header first, then the cookie."""
    if bearer is not None:
        return bearer.credentials
    return request.cookies.get(settings.session_cookie_name)


async def end_session(
    db: AsyncSession,
    request: Request,
    response: Response,
    settings: Settings,
    bearer: HTTPAuthorizationCredentials | None,
) -> None:
    token = session_token(request, settings, bearer)
    if token:
        await db.execute(delete(UserSession).where(UserSession.token_hash == hash_token(token)))
        await db.commit()
    response.delete_cookie(
        settings.session_cookie_name,
        httponly=True,
        secure=settings.cookie_secure,
        samesite="lax",
        path="/",
    )


async def get_current_user(
    request: Request, db: DbSession, settings: AppSettings, bearer: BearerCredentials
) -> User:
    token = session_token(request, settings, bearer)
    if token:
        user = await db.scalar(
            select(User)
            .join(UserSession, UserSession.user_id == User.id)
            .where(
                UserSession.token_hash == hash_token(token),
                UserSession.expires_at > datetime.now(UTC),
                User.is_active,
            )
        )
        if user:
            return user
    raise HTTPException(status.HTTP_401_UNAUTHORIZED, "not_authenticated")


CurrentUser = Annotated[User, Depends(get_current_user)]


async def require_owner(user: CurrentUser) -> User:
    if user.role != Role.OWNER:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "forbidden")
    return user


OwnerUser = Annotated[User, Depends(require_owner)]
