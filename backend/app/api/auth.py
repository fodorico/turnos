import math
from datetime import UTC, datetime, timedelta

from fastapi import APIRouter, HTTPException, Request, Response, status
from sqlalchemy import delete, func, select
from sqlalchemy.exc import IntegrityError

from app.auth import (
    AppSettings,
    BearerCredentials,
    CurrentUser,
    DbSession,
    create_session,
    end_session,
    start_session,
)
from app.models import Business, LoginFailure, Role, User
from app.schemas import ErrorRead, LoginCreate, SignupCreate, TokenRead, UserRead
from app.security import hash_password, verify_password
from app.slugs import free_slug, reserved

router = APIRouter(prefix="/api/auth", tags=["auth"])


@router.post(
    "/signup",
    status_code=status.HTTP_201_CREATED,
    responses={409: {"model": ErrorRead, "description": "email_taken or slug_taken"}},
)
async def signup(
    body: SignupCreate, db: DbSession, response: Response, settings: AppSettings
) -> UserRead:
    """Open a business for free and log in as its owner."""
    if body.slug and (
        reserved(body.slug)
        or await db.scalar(select(Business.id).where(Business.slug == body.slug))
    ):
        raise HTTPException(status.HTTP_409_CONFLICT, "slug_taken")
    business = Business(
        name=body.business_name,
        slug=body.slug or await free_slug(db, body.business_name),
        timezone=body.timezone,
        currency=body.currency,
    )
    db.add(business)
    await db.flush()
    user = User(
        business_id=business.id,
        email=body.email,
        full_name=body.full_name,
        password_hash=await hash_password(body.password),
        role=Role.OWNER,
    )
    db.add(user)
    try:
        await db.commit()
    except IntegrityError:
        await db.rollback()
        raise HTTPException(status.HTTP_409_CONFLICT, "email_taken") from None
    await start_session(db, response, settings, user)
    return UserRead.model_validate(user)


LOGIN_ERRORS: dict[int | str, dict[str, object]] = {
    401: {"model": ErrorRead},
    429: {"model": ErrorRead, "description": "Too many wrong passwords; see Retry-After."},
}


async def _authenticate(db: DbSession, settings: AppSettings, body: LoginCreate) -> User:
    """The account behind the email and password; 401 invalid_credentials otherwise, and 429
    too_many_attempts (with Retry-After in seconds) once the email has too many recent wrong
    passwords."""
    window = timedelta(minutes=settings.login_window_minutes)
    since = datetime.now(UTC) - window
    if settings.login_max_failures:
        count, oldest = (
            await db.execute(
                select(func.count(), func.min(LoginFailure.at)).where(
                    LoginFailure.email == body.email, LoginFailure.at > since
                )
            )
        ).one()
        if count >= settings.login_max_failures and oldest is not None:
            wait = (oldest + window - datetime.now(UTC)).total_seconds()
            raise HTTPException(
                status.HTTP_429_TOO_MANY_REQUESTS,
                "too_many_attempts",
                headers={"Retry-After": str(max(1, math.ceil(wait)))},
            )
    user = await db.scalar(select(User).where(User.email == body.email))
    # Always verify (against a dummy hash when there's no user), so timing reveals nothing.
    valid = await verify_password(body.password, user.password_hash if user else None)
    if not user or not valid or not user.is_active:
        if settings.login_max_failures:
            await db.execute(delete(LoginFailure).where(LoginFailure.at <= since))
            db.add(LoginFailure(email=body.email))
            await db.commit()
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "invalid_credentials")
    await db.execute(delete(LoginFailure).where(LoginFailure.email == body.email))
    return user


@router.post("/login", responses=LOGIN_ERRORS)
async def login(
    body: LoginCreate, db: DbSession, response: Response, settings: AppSettings
) -> UserRead:
    user = await _authenticate(db, settings, body)
    await start_session(db, response, settings, user)
    return UserRead.model_validate(user)


@router.post("/token", responses=LOGIN_ERRORS)
async def token(body: LoginCreate, db: DbSession, settings: AppSettings) -> TokenRead:
    """Log in from a native client: the session token comes in the body, not in a cookie."""
    user = await _authenticate(db, settings, body)
    access_token, expires_at = await create_session(db, settings, user)
    return TokenRead(
        access_token=access_token, expires_at=expires_at, user=UserRead.model_validate(user)
    )


@router.post("/logout", status_code=status.HTTP_204_NO_CONTENT)
async def logout(
    request: Request,
    db: DbSession,
    response: Response,
    settings: AppSettings,
    bearer: BearerCredentials,
) -> None:
    await end_session(db, request, response, settings, bearer)


@router.get("/me", responses={401: {"model": ErrorRead}})
async def me(user: CurrentUser) -> UserRead:
    return UserRead.model_validate(user)
