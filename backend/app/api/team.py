"""The business's team (staff accounts) and its calendar feed."""

import secrets
from datetime import timedelta

from fastapi import APIRouter, HTTPException, Response, status
from sqlalchemy import select
from sqlalchemy.exc import IntegrityError

from app.auth import AppSettings, CurrentUser, DbSession, OwnerUser
from app.bookings import now
from app.ics import escape as _escape
from app.ics import fold as _fold
from app.ics import stamp as _stamp
from app.models import (
    ACTIVE_STATUSES,
    Booking,
    BookingStatus,
    Business,
    Customer,
    Resource,
    Role,
    Service,
    User,
)
from app.schemas import CalendarRead, ErrorRead, StaffCreate, StaffRead, StaffUpdate
from app.security import hash_password

router = APIRouter(tags=["team"])


@router.get("/api/staff")
async def list_staff(user: CurrentUser, db: DbSession) -> list[StaffRead]:
    """Everyone with an account in the business, owner first."""
    users = await db.scalars(
        select(User).where(User.business_id == user.business_id).order_by(User.role, User.id)
    )
    return [StaffRead.model_validate(item) for item in users]


@router.post(
    "/api/staff",
    status_code=status.HTTP_201_CREATED,
    responses={403: {"model": ErrorRead}, 409: {"model": ErrorRead, "description": "email_taken"}},
)
async def add_staff(body: StaffCreate, user: OwnerUser, db: DbSession) -> StaffRead:
    """An account for someone on the team. Staff see and work the agenda, customers and messages;
    only the owner changes the business, its services, resources, team and reports."""
    if body.resource_id is not None:
        await _own_resource(db, user.business_id, body.resource_id)
    member = User(
        business_id=user.business_id,
        email=body.email,
        full_name=body.full_name,
        password_hash=await hash_password(body.password),
        role=Role.STAFF,
        resource_id=body.resource_id,
    )
    db.add(member)
    try:
        await db.commit()
    except IntegrityError:
        await db.rollback()
        raise HTTPException(status.HTTP_409_CONFLICT, "email_taken") from None
    return StaffRead.model_validate(member)


@router.patch(
    "/api/staff/{user_id}",
    responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def update_staff(
    user_id: int, body: StaffUpdate, user: OwnerUser, db: DbSession
) -> StaffRead:
    """Turn a staff account off (it can't sign in) or on again, or link it to its resource (its
    own agenda). The owner can link themselves but can't turn themselves off (409
    cannot_change_owner)."""
    member = await db.scalar(
        select(User).where(User.id == user_id, User.business_id == user.business_id)
    )
    if member is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "user_not_found")
    if body.is_active is not None:
        if member.role == Role.OWNER:
            raise HTTPException(status.HTTP_409_CONFLICT, "cannot_change_owner")
        member.is_active = body.is_active
    if "resource_id" in body.model_fields_set:
        if body.resource_id is not None:
            await _own_resource(db, user.business_id, body.resource_id)
        member.resource_id = body.resource_id
    await db.commit()
    return StaffRead.model_validate(member)


async def _own_resource(db: DbSession, business_id: int, resource_id: int) -> None:
    found = await db.scalar(
        select(Resource.id).where(Resource.id == resource_id, Resource.business_id == business_id)
    )
    if found is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")


def _calendar_url(settings: AppSettings, token: str) -> str:
    return f"{settings.public_api_url.rstrip('/')}/api/calendar/{token}.ics"


@router.get("/api/business/calendar", responses={403: {"model": ErrorRead}})
async def get_calendar(user: OwnerUser, db: DbSession, settings: AppSettings) -> CalendarRead:
    """The address of the agenda as a calendar feed, made the first time it's asked for."""
    business = await db.get_one(Business, user.business_id)
    if business.calendar_token is None:
        business.calendar_token = secrets.token_urlsafe(24)
        await db.commit()
    return CalendarRead(url=_calendar_url(settings, business.calendar_token))


@router.post("/api/business/calendar/rotate", responses={403: {"model": ErrorRead}})
async def rotate_calendar(user: OwnerUser, db: DbSession, settings: AppSettings) -> CalendarRead:
    """A new address; the old one stops working."""
    business = await db.get_one(Business, user.business_id)
    business.calendar_token = secrets.token_urlsafe(24)
    await db.commit()
    return CalendarRead(url=_calendar_url(settings, business.calendar_token))


@router.get("/api/calendar/{token}.ics", responses={404: {"model": ErrorRead}})
async def calendar_feed(token: str, db: DbSession, profesional: int | None = None) -> Response:
    """The agenda from 30 days back to 180 ahead: active and attended bookings; with
    `profesional`, only that professional's."""
    business = await db.scalar(select(Business).where(Business.calendar_token == token))
    if business is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "calendar_not_found")
    at = now()
    rows = await db.execute(
        select(Booking, Service.name, Resource.name, Customer.full_name, Customer.phone)
        .join(Service, Service.id == Booking.service_id)
        .join(Resource, Resource.id == Booking.resource_id)
        .join(Customer, Customer.id == Booking.customer_id)
        .where(
            Booking.business_id == business.id,
            Booking.starts_at >= at - timedelta(days=30),
            Booking.starts_at < at + timedelta(days=180),
            Booking.status.in_((*ACTIVE_STATUSES, BookingStatus.COMPLETED)),
            *([Booking.resource_id == profesional] if profesional is not None else []),
        )
        .order_by(Booking.starts_at)
    )
    lines = [
        "BEGIN:VCALENDAR",
        "VERSION:2.0",
        "PRODID:-//Turnos//Agenda//ES",
        "CALSCALE:GREGORIAN",
        f"X-WR-CALNAME:{_escape(business.name)}",
    ]
    for booking, service, resource, customer, phone in rows.all():
        pending = (
            booking.status != BookingStatus.CONFIRMED and booking.status != BookingStatus.COMPLETED
        )
        lines += [
            "BEGIN:VEVENT",
            f"UID:booking-{booking.id}@turnos",
            f"DTSTAMP:{_stamp(at)}",
            f"DTSTART:{_stamp(booking.starts_at)}",
            f"DTEND:{_stamp(booking.ends_at)}",
            f"SUMMARY:{_escape(f'{service}: {customer}')}",
            f"DESCRIPTION:{_escape(f'{resource} · {phone}' + (' · pendiente' if pending else ''))}",
            f"STATUS:{'TENTATIVE' if pending else 'CONFIRMED'}",
            "END:VEVENT",
        ]
    lines.append("END:VCALENDAR")
    body = "\r\n".join(_fold(line) for line in lines) + "\r\n"
    return Response(body, media_type="text/calendar; charset=utf-8")
