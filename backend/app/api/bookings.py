"""The business's agenda in the panel."""

import secrets
from datetime import UTC, datetime, timedelta
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, Response, status
from sqlalchemy import func, or_, select
from sqlalchemy.orm import selectinload
from sqlalchemy.orm.strategy_options import _AbstractLoad

from app.activity import log
from app.api.deps import Payments
from app.api.toolbox import check_overbook, own_terms, tell_mentioned
from app.auth import AppSettings, CurrentUser, DbSession, OwnerUser
from app.bookings import (
    class_key,
    customer_for,
    expire_holds,
    holds_time,
    new_manage_token,
    now,
    rest_due,
    save_booking,
    start_checkout,
    take_seats,
)
from app.config import Settings
from app.csvfile import csv_response
from app.models import (
    ACTIVE_STATUSES,
    ActivityAction,
    Booking,
    BookingSource,
    BookingStatus,
    Business,
    CancelledBy,
    Customer,
    NotificationKind,
    Payment,
    PaymentStatus,
    Resource,
    Service,
)
from app.notify import (
    booking_changed,
    first_called,
    notification_status,
    queue,
    resend_booking,
    schedule_reminder,
    when,
)
from app.pricing import chosen_extras, price_at
from app.receipts import receipt
from app.schemas import (
    BookingMove,
    BookingRead,
    BookingReviewRead,
    BookingStatusUpdate,
    CompletedCount,
    DurationChange,
    ErrorRead,
    FlagUpdate,
    LabelsUpdate,
    NotificationRead,
    PanelBookingCreate,
    PriceChange,
    Proposal,
    ReceiptRead,
    RecurringBookingCreate,
    RecurringBookingsRead,
    SeriesCancelled,
    StaffNoteUpdate,
    UnpaidBooking,
)
from app.security import hash_token

router = APIRouter(prefix="/api/bookings", tags=["bookings"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}

# Which status a booking can go to from each one, from the panel.
TRANSITIONS: dict[BookingStatus, set[BookingStatus]] = {
    # Accepting it confirms it, or asks the deposit when the service has one.
    BookingStatus.PENDING_APPROVAL: {BookingStatus.CONFIRMED, BookingStatus.CANCELLED},
    BookingStatus.PENDING_DEPOSIT: {BookingStatus.CONFIRMED, BookingStatus.CANCELLED},
    BookingStatus.CONFIRMED: {
        BookingStatus.CANCELLED,
        BookingStatus.COMPLETED,
        BookingStatus.NO_SHOW,
    },
    # Corrections after the fact.
    BookingStatus.COMPLETED: {BookingStatus.NO_SHOW},
    BookingStatus.NO_SHOW: {BookingStatus.COMPLETED},
    BookingStatus.CANCELLED: set(),
    BookingStatus.EXPIRED: set(),
}


def _with_names() -> tuple[_AbstractLoad, ...]:
    return (
        selectinload(Booking.service),
        selectinload(Booking.resource),
        selectinload(Booking.customer),
    )


async def _owned(db: DbSession, business_id: int, booking_id: int) -> Booking:
    booking = await db.scalar(
        select(Booking)
        .where(Booking.id == booking_id, Booking.business_id == business_id)
        .options(*_with_names())
        .with_for_update()
    )
    if booking is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "booking_not_found")
    return booking


async def _read(db: DbSession, business_id: int, booking_id: int) -> BookingRead:
    db.expire_all()
    booking = await db.scalar(
        select(Booking)
        .where(Booking.id == booking_id, Booking.business_id == business_id)
        .options(*_with_names())
    )
    assert booking is not None
    return BookingRead.model_validate(booking)


@router.get("")
async def list_bookings(
    user: CurrentUser,
    db: DbSession,
    starts_from: Annotated[datetime, Query(alias="from")],
    starts_to: Annotated[datetime, Query(alias="to")],
    settings: AppSettings,
    resource_id: int | None = None,
    status_in: Annotated[list[BookingStatus] | None, Query(alias="status")] = None,
    mine: bool = False,
) -> list[BookingRead]:
    """Bookings starting in [from, to), oldest first; at most 62 days at a time. `mine` keeps
    those on the resource linked to the account (409 no_resource when none is)."""
    if starts_to <= starts_from or starts_to - starts_from > timedelta(days=62):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_range")
    if mine:
        if user.resource_id is None:
            raise HTTPException(status.HTTP_409_CONFLICT, "no_resource")
        resource_id = user.resource_id
    await expire_holds(db, now())
    business = await db.get_one(Business, user.business_id)
    if business.auto_complete:
        await complete_past(db, settings, business.id, now())
    await db.commit()
    query = (
        select(Booking)
        .where(
            Booking.business_id == user.business_id,
            Booking.starts_at >= starts_from,
            Booking.starts_at < starts_to,
        )
        .options(*_with_names())
        .order_by(Booking.starts_at, Booking.id)
    )
    if resource_id is not None:
        query = query.where(Booking.resource_id == resource_id)
    if status_in:
        query = query.where(Booking.status.in_(status_in))
    found = list(await db.scalars(query))
    came: dict[int, list[datetime]] = {}
    if found:
        for customer_id, starts_at in await db.execute(
            select(Booking.customer_id, Booking.starts_at).where(
                Booking.customer_id.in_({b.customer_id for b in found}),
                Booking.status == BookingStatus.COMPLETED,
            )
        ):
            came.setdefault(customer_id, []).append(starts_at)
    # What's paid online for each, for what's left to pay (as rest_due works it out).
    online: dict[int, int] = {}
    if found:
        for booking_id, paid in await db.execute(
            select(Payment.booking_id, func.sum(Payment.amount_minor))
            .where(
                Payment.booking_id.in_([b.id for b in found]),
                Payment.status == PaymentStatus.APPROVED,
            )
            .group_by(Payment.booking_id)
        ):
            online[booking_id] = int(paid or 0)

    def due(booking: Booking) -> int:
        if booking.customer_package_id is not None:
            return 0
        paid = (
            online.get(booking.id, 0)
            + booking.gift_card_minor
            + booking.credit_minor
            + booking.counter_paid_minor
        )
        return max(0, booking.price_minor - paid)

    return [
        BookingRead.model_validate(booking).model_copy(
            update={
                "visits_before": sum(
                    1 for at in came.get(booking.customer_id, []) if at < booking.starts_at
                ),
                "rest_due_minor": due(booking),
            }
        )
        for booking in found
    ]


@router.get("/review")
async def review_bookings(user: CurrentUser, db: DbSession) -> list[BookingReviewRead]:
    """What needs a look, 100 at most: upcoming bookings waiting for approval (soonest first),
    deposits to give back, then bookings of the last 14 days that ended without being marked
    attended or no-show (latest first)."""
    await expire_holds(db, now())
    await db.commit()
    at = now()
    base = select(Booking).where(Booking.business_id == user.business_id).options(*_with_names())
    approve = await db.scalars(
        base.where(Booking.status == BookingStatus.PENDING_APPROVAL, Booking.starts_at >= at)
        .order_by(Booking.starts_at, Booking.id)
        .limit(100)
    )
    refund = await db.scalars(
        base.where(Booking.refund_due.is_(True)).order_by(Booking.starts_at, Booking.id).limit(100)
    )
    close = await db.scalars(
        base.where(
            Booking.status == BookingStatus.CONFIRMED,
            Booking.ends_at <= at,
            Booking.ends_at > at - timedelta(days=14),
        )
        .order_by(Booking.starts_at.desc(), Booking.id.desc())
        .limit(100)
    )
    items = [
        BookingReviewRead(reason=reason, booking=BookingRead.model_validate(booking))
        for reason, rows in (("approve", approve), ("refund", refund), ("close", close))
        for booking in rows
    ]
    return items[:100]


@router.get("/search", responses={422: {"model": ErrorRead}})
async def search_bookings(
    user: CurrentUser, db: DbSession, q: Annotated[str, Query(min_length=2, max_length=80)]
) -> list[BookingRead]:
    """Bookings whose code is the text or whose labels or notes hold it, or of customers whose name,
    phone or email holds it, any date: upcoming ones first (soonest first), then past ones
    (latest first), 50 at most."""
    await expire_holds(db, now())
    await db.commit()
    text = q.strip()
    digits = "".join(c for c in text if c.isdigit())
    pattern = f"%{text}%"
    matches = [
        Customer.full_name.ilike(pattern),
        Customer.email.ilike(pattern),
        Booking.code == text.upper(),
        Customer.document.ilike(pattern),
        func.array_to_string(Booking.labels, " ").ilike(pattern),
        Booking.note.ilike(pattern),
        Booking.staff_note.ilike(pattern),
    ]
    if len(digits) >= 3:
        matches.append(Customer.phone.like(f"%{digits}%"))
    base = (
        select(Booking)
        .join(Customer, Customer.id == Booking.customer_id)
        .where(Booking.business_id == user.business_id, or_(*matches))
        .options(*_with_names())
    )
    at = now()
    upcoming = await db.scalars(
        base.where(Booking.starts_at >= at).order_by(Booking.starts_at, Booking.id).limit(50)
    )
    found = list(upcoming)
    if len(found) < 50:
        past = await db.scalars(
            base.where(Booking.starts_at < at)
            .order_by(Booking.starts_at.desc(), Booking.id.desc())
            .limit(50 - len(found))
        )
        found += list(past)
    return [BookingRead.model_validate(booking) for booking in found]


@router.get("/unpaid")
async def unpaid_bookings(user: CurrentUser, db: DbSession) -> list[UnpaidBooking]:
    """Attended bookings of the last 180 days with part of the price still unpaid (what the
    customer owes), oldest first, 200 at most."""
    at = now()
    rows = await db.scalars(
        select(Booking)
        .where(
            Booking.business_id == user.business_id,
            Booking.status == BookingStatus.COMPLETED,
            Booking.starts_at >= at - timedelta(days=180),
            Booking.customer_package_id.is_(None),
            Booking.price_minor > 0,
        )
        .order_by(Booking.starts_at, Booking.id)
        .options(*_with_names())
    )
    owed = []
    for booking in rows:
        due = await rest_due(db, booking)
        if due > 0:
            owed.append(
                UnpaidBooking(
                    booking_id=booking.id,
                    starts_at=booking.starts_at,
                    customer_id=booking.customer_id,
                    customer_name=booking.customer.full_name,
                    customer_phone=booking.customer.phone,
                    service_name=booking.service.name,
                    price_minor=booking.price_minor,
                    due_minor=due,
                )
            )
        if len(owed) >= 200:
            break
    return owed


@router.get("/export.csv", responses={403: {"model": ErrorRead}, 422: {"model": ErrorRead}})
async def export_bookings(
    user: OwnerUser,
    db: DbSession,
    starts_from: Annotated[datetime, Query(alias="from")],
    starts_to: Annotated[datetime, Query(alias="to")],
) -> Response:
    """Bookings starting in [from, to) as a CSV, at most 366 days, in the business's time."""
    if starts_to <= starts_from or starts_to - starts_from > timedelta(days=366):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_range")
    business = await db.get_one(Business, user.business_id)
    tz = ZoneInfo(business.timezone)
    bookings = await db.scalars(
        select(Booking)
        .where(
            Booking.business_id == business.id,
            Booking.starts_at >= starts_from,
            Booking.starts_at < starts_to,
        )
        .options(*_with_names())
        .order_by(Booking.starts_at, Booking.id)
    )
    rows = [
        (
            booking.starts_at.astimezone(tz).strftime("%Y-%m-%d"),
            booking.starts_at.astimezone(tz).strftime("%H:%M"),
            booking.service.name,
            booking.resource.name,
            booking.customer.full_name,
            booking.customer.phone,
            booking.seats,
            booking.status.value,
            "online" if booking.source == BookingSource.ONLINE else "panel",
            f"{booking.price_minor / 100:.2f}",
            f"{booking.deposit_minor / 100:.2f}",
            "si" if booking.deposit_paid else "no",
            booking.coupon_code or "",
            booking.note,
        )
        for booking in bookings
    ]
    header = (
        "fecha",
        "hora",
        "servicio",
        "recurso",
        "cliente",
        "telefono",
        "personas",
        "estado",
        "origen",
        "precio",
        "sena",
        "sena_pagada",
        "cupon",
        "nota",
    )
    return csv_response("turnos.csv", header, rows)


async def _service_and_resource(
    db: DbSession, business_id: int, service_id: int, resource_id: int
) -> tuple[Service, Resource]:
    service = await db.scalar(
        select(Service)
        .where(Service.id == service_id, Service.business_id == business_id)
        .options(selectinload(Service.resources))
    )
    if service is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
    resource = next((item for item in service.resources if item.id == resource_id), None)
    if resource is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
    return service, resource


@router.post(
    "",
    status_code=status.HTTP_201_CREATED,
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def create_panel_booking(
    body: PanelBookingCreate, user: CurrentUser, db: DbSession, settings: AppSettings
) -> BookingRead:
    """Book for a customer from the panel: confirmed, no deposit, outside the working hours too;
    only another active booking on the resource stops it (409 slot_taken)."""
    business = await db.get_one(Business, user.business_id)
    service, resource = await _service_and_resource(
        db, business.id, body.service_id, body.resource_id
    )
    await expire_holds(db, now())
    customer = await customer_for(db, business, body.customer)
    starts_at = body.starts_at.astimezone(UTC)
    pricing = await price_at(
        db,
        business,
        service,
        starts_at,
        await chosen_extras(db, service, body.extra_ids),
        resource.id,
    )
    pricing.extras = [*pricing.extras, *await own_terms(db, service, customer)]
    ends_at = starts_at + timedelta(minutes=service.duration_minutes + pricing.extra_minutes)
    key = await take_seats(db, service, resource.id, starts_at, body.seats, now())
    if body.overbook:
        await check_overbook(db, business, starts_at)
    booking = Booking(
        business_id=business.id,
        service_id=service.id,
        resource_id=resource.id,
        customer_id=customer.id,
        starts_at=starts_at,
        ends_at=ends_at,
        blocked_until=ends_at + timedelta(minutes=service.buffer_minutes),
        status=BookingStatus.CONFIRMED,
        source=BookingSource.PANEL,
        created_by_name=user.full_name or user.email,
        price_minor=pricing.per_person_minor * body.seats,
        deposit_minor=0,
        currency=business.currency,
        manage_token_hash=hash_token(new_manage_token()),
        note=body.note,
        seats=body.seats,
        class_key=key,
        extras=pricing.snapshot(),
        extra_minutes=pricing.extra_minutes,
        adjustment_minor=pricing.adjustment_minor * body.seats,
        tentative_until=now() + timedelta(hours=business.pencil_hours) if body.tentative else None,
        overbooked=body.overbook,
    )
    db.add(booking)
    await save_booking(db)
    await booking_changed(db, settings, booking, None, now())
    await log(db, user, ActivityAction.BOOKING_CREATED, now(), booking)
    await db.commit()
    return await _read(db, business.id, booking.id)


@router.post(
    "/recurring",
    status_code=status.HTTP_201_CREATED,
    responses={404: {"model": ErrorRead}},
)
async def create_recurring_bookings(
    body: RecurringBookingCreate, user: CurrentUser, db: DbSession, settings: AppSettings
) -> RecurringBookingsRead:
    """A weekly series ("turno fijo") booked from the panel: the same service, resource and local
    time every `every_weeks` weeks. Times already taken are skipped and listed."""
    at = now()
    business = await db.get_one(Business, user.business_id)
    service, resource = await _service_and_resource(
        db, business.id, body.service_id, body.resource_id
    )
    await expire_holds(db, at)
    customer = await customer_for(db, business, body.customer)
    tz = ZoneInfo(business.timezone)
    first = body.starts_at.astimezone(tz)
    series_id = secrets.token_hex(8)
    created: list[Booking] = []
    skipped: list[datetime] = []
    for n in range(body.count):
        local = datetime.combine(
            first.date() + timedelta(weeks=n * body.every_weeks), first.time(), tzinfo=tz
        )
        starts_at = local.astimezone(UTC)
        ends_at = starts_at + timedelta(minutes=service.duration_minutes)
        blocked_until = ends_at + timedelta(minutes=service.buffer_minutes)
        key = class_key(service, resource.id, starts_at)
        clash = select(Booking.id).where(
            Booking.resource_id == resource.id,
            Booking.starts_at < blocked_until,
            Booking.blocked_until > starts_at,
            holds_time(at),
        )
        if key is not None:
            # The class's own bookings at that time share it while there are seats.
            clash = clash.where(or_(Booking.class_key.is_(None), Booking.class_key != key))
        taken = await db.scalar(clash)
        full = False
        if key is not None and taken is None:
            try:
                await take_seats(db, service, resource.id, starts_at, body.seats, at)
            except HTTPException:
                full = True
        if (
            taken is not None
            or full
            or any(b.starts_at < blocked_until and b.blocked_until > starts_at for b in created)
        ):
            skipped.append(starts_at)
            continue
        booking = Booking(
            business_id=business.id,
            service_id=service.id,
            resource_id=resource.id,
            customer_id=customer.id,
            starts_at=starts_at,
            ends_at=ends_at,
            blocked_until=blocked_until,
            status=BookingStatus.CONFIRMED,
            source=BookingSource.PANEL,
            created_by_name=user.full_name or user.email,
            price_minor=service.price_minor * body.seats,
            deposit_minor=0,
            currency=business.currency,
            manage_token_hash=hash_token(new_manage_token()),
            note=body.note,
            series_id=series_id,
            seats=body.seats,
            class_key=key,
        )
        db.add(booking)
        created.append(booking)
    await save_booking(db)
    if created:
        await log(
            db, user, ActivityAction.SERIES_CREATED, at, created[0], amount_minor=len(created)
        )
    for index, booking in enumerate(created):
        if index == 0:
            await booking_changed(db, settings, booking, None, at)
        else:
            # One message for the series; each booking still gets its reminder.
            await schedule_reminder(db, business, booking, at)
    ids = [booking.id for booking in created]
    business_id = business.id
    await db.commit()
    return RecurringBookingsRead(
        series_id=series_id,
        created=[await _read(db, business_id, booking_id) for booking_id in ids],
        skipped=skipped,
    )


@router.post(
    "/{booking_id}/series/cancel",
    responses={
        404: {"model": ErrorRead},
        409: {"model": ErrorRead, "description": "not_in_series"},
    },
)
async def cancel_series(
    booking_id: int, user: CurrentUser, db: DbSession, settings: AppSettings
) -> SeriesCancelled:
    """Cancel this booking and the series' later ones that are still active."""
    at = now()
    await expire_holds(db, at)
    booking = await _owned(db, user.business_id, booking_id)
    if booking.series_id is None:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_in_series")
    later = list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == user.business_id,
                Booking.series_id == booking.series_id,
                Booking.starts_at >= booking.starts_at,
                Booking.status.in_(ACTIVE_STATUSES),
            )
        )
    )
    for item in later:
        before = item.status
        item.status = BookingStatus.CANCELLED
        item.cancelled_by = CancelledBy.BUSINESS
        item.hold_expires_at = None
        item.refund_due = item.deposit_paid
        await booking_changed(db, settings, item, before, at)
    if later:
        await log(db, user, ActivityAction.SERIES_CANCELLED, at, booking, amount_minor=len(later))
    await db.commit()
    return SeriesCancelled(cancelled=len(later))


@router.post(
    "/{booking_id}/status",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def set_booking_status(
    booking_id: int,
    body: BookingStatusUpdate,
    user: CurrentUser,
    db: DbSession,
    settings: AppSettings,
    payments: Payments,
) -> BookingRead:
    """Accept or reject a booking waiting for approval, confirm one (e.g. the deposit came by
    transfer), cancel, or mark it done or a no-show. Accepting a booking whose service asks a
    deposit leaves it waiting for the deposit, with its hold starting then, unless
    `deposit_paid: true` says it came another way. A business's cancel marks a paid deposit to
    give back; `refund_due: false` records that it was."""
    at = now()
    await expire_holds(db, at)
    booking = await _owned(db, user.business_id, booking_id)
    if body.status != booking.status:
        if body.status not in TRANSITIONS[booking.status]:
            raise HTTPException(status.HTTP_409_CONFLICT, "invalid_transition")
        if (
            booking.status == BookingStatus.PENDING_APPROVAL
            and body.status == BookingStatus.CONFIRMED
            and booking.deposit_minor > 0
            and not booking.deposit_paid
            and not body.deposit_paid
        ):
            business = await db.get_one(Business, user.business_id)
            booking.status = BookingStatus.PENDING_DEPOSIT
            booking.hold_expires_at = at + timedelta(minutes=business.deposit_hold_minutes)
            payment = await start_checkout(
                db, settings, payments, business, booking, booking.service.name, None
            )
            await booking_changed(
                db,
                settings,
                booking,
                BookingStatus.PENDING_APPROVAL,
                at,
                checkout_url=payment.checkout_url,
            )
            await log(db, user, ActivityAction.STATUS_CHANGED, at, booking, booking.status.value)
            await db.commit()
            return await _read(db, user.business_id, booking.id)
        before = booking.status
        booking.status = body.status
        if body.status == BookingStatus.CANCELLED:
            booking.cancelled_by = CancelledBy.BUSINESS
            booking.cancel_reason = body.cancel_reason
            booking.refund_due = booking.deposit_paid or bool(body.deposit_paid)
        if body.status not in ACTIVE_STATUSES or body.status == BookingStatus.CONFIRMED:
            booking.hold_expires_at = None
        await booking_changed(db, settings, booking, before, at)
        await log(db, user, ActivityAction.STATUS_CHANGED, at, booking, body.status.value)
    if body.deposit_paid is not None:
        booking.deposit_paid = body.deposit_paid
    if body.refund_due is not None:
        booking.refund_due = body.refund_due
    await db.commit()
    return await _read(db, user.business_id, booking.id)


@router.put("/{booking_id}/staff-note", responses={404: {"model": ErrorRead}})
async def set_staff_note(
    booking_id: int, body: StaffNoteUpdate, user: CurrentUser, db: DbSession
) -> BookingRead:
    """The team's own note on the booking (what to prepare, what was agreed); the customer
    never sees it. An empty note takes it off."""
    booking = await _owned(db, user.business_id, booking_id)
    if booking.staff_note != body.note:
        booking.staff_note = body.note
        await log(db, user, ActivityAction.STAFF_NOTE, now(), booking)
        await tell_mentioned(db, booking, body.note, user.full_name or user.email)
    await db.commit()
    return await _read(db, user.business_id, booking.id)


@router.post(
    "/{booking_id}/resend",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead, "description": "not_active"}},
)
async def resend_confirmation(
    booking_id: int, user: CurrentUser, db: DbSession
) -> NotificationRead:
    """Send the customer the booking's details again (simulated), for when they lost them."""
    at = now()
    booking = await _owned(db, user.business_id, booking_id)
    if booking.status not in ACTIVE_STATUSES:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    sent = await resend_booking(db, booking, at)
    customer = await db.get_one(Customer, booking.customer_id)
    read = NotificationRead(
        id=sent.id,
        kind=sent.kind,
        channel=sent.channel,
        to=sent.to,
        customer_name=customer.full_name,
        booking_id=booking.id,
        body=sent.body,
        send_at=sent.send_at,
        status=notification_status(sent, booking, at),
    )
    await db.commit()
    return read


@router.put(
    "/{booking_id}/price",
    responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def change_price(
    booking_id: int, body: PriceChange, user: OwnerUser, db: DbSession
) -> BookingRead:
    """The owner changes one booking's price (a courtesy, a surcharge), not below what was
    already paid online; the difference counts as a discount (or the discount shrinks). The
    reason goes in the team's note. 409 below_paid."""
    booking = await _owned(db, user.business_id, booking_id)
    paid = booking.deposit_minor if booking.deposit_paid else 0
    if body.price_minor < paid:
        raise HTTPException(status.HTTP_409_CONFLICT, "below_paid")
    booking.discount_minor = max(0, booking.discount_minor + booking.price_minor - body.price_minor)
    booking.price_minor = body.price_minor
    if body.reason:
        line = f"Precio cambiado: {body.reason}"
        booking.staff_note = f"{booking.staff_note}\n{line}".strip()[:1000]
    await db.commit()
    return await _read(db, user.business_id, booking.id)


async def complete_past(db: DbSession, settings: Settings, business_id: int, at: datetime) -> int:
    """Mark as attended the business's confirmed bookings that already ended (each with what
    attending sets off: the review request, the follow-up); how many."""
    ended = list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == business_id,
                Booking.status == BookingStatus.CONFIRMED,
                Booking.ends_at <= at,
            )
        )
    )
    for booking in ended:
        booking.status = BookingStatus.COMPLETED
        await booking_changed(db, settings, booking, BookingStatus.CONFIRMED, at)
    return len(ended)


@router.post("/complete-past")
async def complete_past_bookings(
    user: CurrentUser, db: DbSession, settings: AppSettings
) -> CompletedCount:
    """Mark every confirmed booking that already ended as attended, in one go."""
    done = await complete_past(db, settings, user.business_id, now())
    await db.commit()
    return CompletedCount(completed=done)


@router.put(
    "/{booking_id}/duration",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def change_duration(
    booking_id: int, body: DurationChange, user: CurrentUser, db: DbSession
) -> BookingRead:
    """Make one booking longer or shorter (it ran over, it's a quick one). 409 slot_taken when
    the longer time runs into another booking; 409 group_class for a place in a class; 409
    not_active when it's not active."""
    booking = await _owned(db, user.business_id, booking_id)
    if booking.status not in ACTIVE_STATUSES:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    if booking.class_key:
        raise HTTPException(status.HTTP_409_CONFLICT, "group_class")
    extra = booking.blocked_until - booking.ends_at
    booking.ends_at = booking.starts_at + timedelta(minutes=body.minutes)
    booking.blocked_until = booking.ends_at + extra
    await save_booking(db)
    await db.commit()
    return await _read(db, user.business_id, booking.id)


@router.post(
    "/{booking_id}/propose",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}, 422: {"model": ErrorRead}},
)
async def propose_time(
    booking_id: int, body: Proposal, user: CurrentUser, db: DbSession
) -> BookingRead:
    """Propose the customer another time (simulated message); they accept or decline it from
    their link, and the booking moves only when they accept. 422 past_time; 409 not_active."""
    booking = await _owned(db, user.business_id, booking_id)
    if booking.status not in ACTIVE_STATUSES:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    starts_at = body.starts_at.astimezone(UTC)
    if starts_at <= now():
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "past_time")
    booking.proposed_starts_at = starts_at
    business = await db.get_one(Business, user.business_id)
    customer = await db.get_one(Customer, booking.customer_id)
    await queue(
        db,
        business,
        customer,
        NotificationKind.NOTICE,
        f"Hola {first_called(customer)}, {business.name} te propone pasar tu turno "
        f"del {when(business, booking.starts_at)} al {when(business, starts_at)}. Respondé "
        "desde el link de tu turno; si no, queda como está.",
        now(),
        booking,
    )
    await db.commit()
    return await _read(db, user.business_id, booking.id)


@router.put("/{booking_id}/flag", responses={404: {"model": ErrorRead}})
async def set_flag(
    booking_id: int, body: FlagUpdate, user: CurrentUser, db: DbSession
) -> BookingRead:
    """Mark a booking to keep an eye on it, or take the mark off; the agenda can show only
    the marked ones."""
    booking = await _owned(db, user.business_id, booking_id)
    booking.flagged = body.flagged
    await db.commit()
    return await _read(db, user.business_id, booking.id)


@router.put("/{booking_id}/labels", responses={404: {"model": ErrorRead}})
async def set_labels(
    booking_id: int, body: LabelsUpdate, user: CurrentUser, db: DbSession
) -> BookingRead:
    """The team's labels on the booking, up to 5 (first session, check-up); the customer never
    sees them. An empty list takes them off."""
    booking = await _owned(db, user.business_id, booking_id)
    booking.labels = list(dict.fromkeys(body.labels))
    await db.commit()
    return await _read(db, user.business_id, booking.id)


@router.get("/{booking_id}/receipt", responses={404: {"model": ErrorRead}})
async def booking_receipt(booking_id: int, user: CurrentUser, db: DbSession) -> ReceiptRead:
    """The booking's receipt, to send the customer."""
    return await receipt(db, await _owned(db, user.business_id, booking_id), now())


@router.post(
    "/{booking_id}/move",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def move_booking(
    booking_id: int, body: BookingMove, user: CurrentUser, db: DbSession, settings: AppSettings
) -> BookingRead:
    """Move an active booking to another time or resource; only another active booking stops
    it."""
    await expire_holds(db, now())
    booking = await _owned(db, user.business_id, booking_id)
    if booking.status not in ACTIVE_STATUSES:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    service, resource = await _service_and_resource(
        db, user.business_id, booking.service_id, body.resource_id or booking.resource_id
    )
    starts_at = body.starts_at.astimezone(UTC)
    booking.class_key = await take_seats(
        db, service, resource.id, starts_at, booking.seats, now(), except_booking=booking.id
    )
    length = booking.ends_at - booking.starts_at
    extra = booking.blocked_until - booking.ends_at
    moved_from = booking.starts_at
    booking.resource_id = resource.id
    booking.starts_at = starts_at
    booking.ends_at = starts_at + length
    booking.blocked_until = booking.ends_at + extra
    await save_booking(db)
    if moved_from != starts_at:
        await booking_changed(db, settings, booking, booking.status, now(), moved_from=moved_from)
    await log(db, user, ActivityAction.BOOKING_MOVED, now(), booking, moved_to=starts_at)
    await db.commit()
    return await _read(db, user.business_id, booking.id)
