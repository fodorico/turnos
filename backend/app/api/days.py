"""One day of the agenda: the team's note, a message to everyone booked and cancelling it all."""

from datetime import date, datetime, time, timedelta
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, status
from sqlalchemy import select

from app.activity import log
from app.auth import AppSettings, CurrentUser, DbSession, OwnerUser
from app.bookings import expire_holds, now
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
)
from app.notify import booking_changed, queue
from app.schemas import (
    DayCancel,
    DayCancelled,
    DayNoteRead,
    DayNoteUpdate,
    DayNotice,
    DayNoticeSent,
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
