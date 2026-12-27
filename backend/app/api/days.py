"""One day of the agenda: the team's note, a message to everyone booked, moving one
professional's bookings to another and cancelling it all."""

from datetime import date, datetime, time, timedelta
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, status
from sqlalchemy import select
from sqlalchemy.orm import selectinload

from app.activity import log
from app.auth import AppSettings, CurrentUser, DbSession, OwnerUser
from app.bookings import busy_times, expire_holds, now
from app.models import (
    ACTIVE_STATUSES,
    ActivityAction,
    Booking,
    BookingStatus,
    Business,
    CancelledBy,
    Closure,
    Customer,
    DayNote,
    NotificationKind,
    Resource,
    Service,
)
from app.notify import booking_changed, queue
from app.schemas import (
    DayCancel,
    DayCancelled,
    DayCompleted,
    DayNoteRead,
    DayNoteUpdate,
    DayNotice,
    DayNoticeSent,
    DayReassign,
    DayReassigned,
    ErrorRead,
)

router = APIRouter(prefix="/api/days", tags=["days"])


def _bounds(business: Business, day: date) -> tuple[datetime, datetime]:
    tz = ZoneInfo(business.timezone)
    start = datetime.combine(day, time(), tzinfo=tz)
    return start, datetime.combine(day + timedelta(days=1), time(), tzinfo=tz)


async def _active(db: DbSession, business: Business, day: date) -> list[Booking]:
    start, end = _bounds(business, day)
    return list(
        await db.scalars(
            select(Booking)
            .where(
                Booking.business_id == business.id,
                Booking.status.in_(ACTIVE_STATUSES),
                Booking.starts_at >= start,
                Booking.starts_at < end,
            )
            .order_by(Booking.starts_at, Booking.id)
        )
    )


@router.get("/notes", responses={422: {"model": ErrorRead}})
async def list_notes(
    user: CurrentUser,
    db: DbSession,
    from_: Annotated[date, Query(alias="from")],
    to: Annotated[date, Query()],
) -> list[DayNoteRead]:
    """The team's notes between two local dates, both included (at most 62 days)."""
    if to < from_ or (to - from_).days > 62:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_range")
    notes = await db.scalars(
        select(DayNote)
        .where(DayNote.business_id == user.business_id, DayNote.day >= from_, DayNote.day <= to)
        .order_by(DayNote.day)
    )
    return [DayNoteRead.model_validate(note) for note in notes]


@router.put("/{day}/note")
async def save_note(
    day: date, body: DayNoteUpdate, user: CurrentUser, db: DbSession
) -> DayNoteRead:
    """Write the day's note for the team; an empty one takes it down."""
    note = await db.scalar(
        select(DayNote).where(DayNote.business_id == user.business_id, DayNote.day == day)
    )
    if not body.body:
        if note is not None:
            await db.delete(note)
            await db.commit()
        return DayNoteRead(day=day, body="")
    if note is None:
        note = DayNote(business_id=user.business_id, day=day, body=body.body)
        db.add(note)
    else:
        note.body = body.body
    await db.commit()
    return DayNoteRead(day=day, body=note.body)


@router.post(
    "/{day}/notice",
    responses={422: {"model": ErrorRead, "description": "no_recipients: nobody booked that day"}},
)
async def send_notice(
    day: date, body: DayNotice, user: CurrentUser, db: DbSession
) -> DayNoticeSent:
    """A message, now, to each customer with an active booking that day (one each, simulated
    like every message), e.g. a delay or a change of place."""
    business = await db.get_one(Business, user.business_id)
    at = now()
    await expire_holds(db, at)
    seen: set[int] = set()
    for booking in await _active(db, business, day):
        if booking.customer_id in seen:
            continue
        seen.add(booking.customer_id)
        customer = await db.get_one(Customer, booking.customer_id)
        text = f"Hola {customer.full_name.split()[0] if customer.full_name.split() else ''}, " + (
            f"un aviso de {business.name}: {body.body}"
        )
        await queue(db, business, customer, NotificationKind.NOTICE, text, at, booking)
    if not seen:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "no_recipients")
    await db.commit()
    return DayNoticeSent(recipients=len(seen))


@router.post("/{day}/cancel", responses={403: {"model": ErrorRead}})
async def cancel_day(
    day: date, body: DayCancel, user: OwnerUser, db: DbSession, settings: AppSettings
) -> DayCancelled:
    """Cancel every active booking that day (each customer hears it, simulated, and a paid
    deposit is marked to give back) and, with `close`, close the day so nobody books it."""
    business = await db.get_one(Business, user.business_id)
    at = now()
    await expire_holds(db, at)
    bookings = await _active(db, business, day)
    for booking in bookings:
        before = booking.status
        booking.status = BookingStatus.CANCELLED
        booking.cancelled_by = CancelledBy.BUSINESS
        booking.cancel_reason = body.reason
        booking.hold_expires_at = None
        booking.refund_due = booking.deposit_paid
        await booking_changed(db, settings, booking, before, at)
        await log(db, user, ActivityAction.STATUS_CHANGED, at, booking, booking.status.value)
    if body.close:
        start, end = _bounds(business, day)
        db.add(Closure(business_id=business.id, starts_at=start, ends_at=end, reason=body.reason))
    await db.commit()
    return DayCancelled(cancelled=len(bookings), closed=body.close)


@router.post(
    "/{day}/reassign",
    responses={404: {"model": ErrorRead}, 422: {"model": ErrorRead}},
)
async def reassign_day(
    day: date, body: DayReassign, user: CurrentUser, db: DbSession
) -> DayReassigned:
    """Move one professional's bookings that day to another, e.g. when someone can't come. A
    booking moves only when the other one does that service and is free then; group classes
    stay."""
    if body.from_resource_id == body.to_resource_id:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "same_resource")
    business = await db.get_one(Business, user.business_id)
    people = {
        resource.id: resource
        for resource in await db.scalars(
            select(Resource).where(
                Resource.business_id == business.id,
                Resource.id.in_([body.from_resource_id, body.to_resource_id]),
            )
        )
    }
    target = people.get(body.to_resource_id)
    if body.from_resource_id not in people or target is None or not target.is_active:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
    at = now()
    await expire_holds(db, at)
    bookings = [
        booking
        for booking in await _active(db, business, day)
        if booking.resource_id == body.from_resource_id
    ]
    services = {
        service.id: service
        for service in await db.scalars(
            select(Service)
            .where(Service.id.in_({booking.service_id for booking in bookings}))
            .options(selectinload(Service.resources))
        )
    }
    moved = 0
    for booking in bookings:
        service = services[booking.service_id]
        if booking.class_key is not None or target.id not in {r.id for r in service.resources}:
            continue
        busy = await busy_times(
            db, business.id, [target.id], booking.starts_at, booking.blocked_until, at
        )
        if busy.get(target.id):
            continue
        booking.resource_id = target.id
        await db.flush()
        moved += 1
        await log(db, user, ActivityAction.BOOKING_MOVED, at, booking, moved_to=booking.starts_at)
        if body.notify:
            customer = await db.get_one(Customer, booking.customer_id)
            first = customer.full_name.split()[0] if customer.full_name.split() else ""
            local = booking.starts_at.astimezone(ZoneInfo(business.timezone)).strftime("%H:%M")
            text = (
                f"Hola {first}, en {business.name} tu turno de las {local} va a ser con "
                f"{target.name}. El horario sigue igual."
            )
            await queue(db, business, customer, NotificationKind.NOTICE, text, at, booking)
    await db.commit()
    return DayReassigned(moved=moved, kept=len(bookings) - moved)


@router.post("/{day}/complete-past")
async def complete_past(
    day: date, user: CurrentUser, db: DbSession, settings: AppSettings
) -> DayCompleted:
    """Mark as attended every confirmed booking of that day that already ended, at once, as if
    each were marked by hand (their thanks and review requests go out, simulated)."""
    business = await db.get_one(Business, user.business_id)
    at = now()
    await expire_holds(db, at)
    done = 0
    for booking in await _active(db, business, day):
        if booking.status != BookingStatus.CONFIRMED or booking.ends_at > at:
            continue
        booking.status = BookingStatus.COMPLETED
        booking.hold_expires_at = None
        await booking_changed(db, settings, booking, BookingStatus.CONFIRMED, at)
        await log(db, user, ActivityAction.STATUS_CHANGED, at, booking, booking.status.value)
        done += 1
    await db.commit()
    return DayCompleted(completed=done)
