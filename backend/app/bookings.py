"""Booking rules shared by the public page and the panel: free times, holding a time while the
deposit is paid, and what a payment's outcome does to its booking."""

import logging
import secrets
from collections import defaultdict
from datetime import UTC, date, datetime, time, timedelta
from typing import Any
from urllib.parse import quote
from zoneinfo import ZoneInfo

from fastapi import HTTPException, status
from sqlalchemy import and_, func, literal_column, or_, select, update
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload
from sqlalchemy.sql import ColumnElement

from app.availability import Window, day_bounds, free_starts, look_busy, touches
from app.club import active_membership, cancel_fee, debt_of, included_left, local_day
from app.config import Settings
from app.loyalty import card, completed_visits
from app.models import (
    ACTIVE_STATUSES,
    Booking,
    BookingPhoto,
    BookingSource,
    BookingStatus,
    Business,
    CancelledBy,
    Closure,
    Customer,
    CustomerPackage,
    NoShowRule,
    Payment,
    PaymentKind,
    PaymentStatus,
    PhotoKind,
    Resource,
    Review,
    Service,
    SpecialHours,
    TimeOff,
    WaitlistEntry,
    WorkingHours,
)
from app.notify import booking_changed, manage_url
from app.payments import CheckoutRequest, PaymentProvider, PaymentResult
from app.pricing import Pricing
from app.sales import Credits, release_credits
from app.schemas import BookedExtraRead, CustomerIn, PublicBookingRead
from app.security import hash_token

logger = logging.getLogger(__name__)

Interval = tuple[datetime, datetime]


def now() -> datetime:
    return datetime.now(UTC)


def window(business: Business, at: datetime, service: Service | None = None) -> Window:
    """When customers can book online: from the notice ahead to the last day ahead, each the
    service's own when it has one and otherwise the business's."""
    tz = ZoneInfo(business.timezone)
    today = at.astimezone(tz).date()
    notice = business.min_notice_minutes
    days = business.max_days_ahead
    if service is not None and service.min_notice_minutes is not None:
        notice = service.min_notice_minutes
    if service is not None and service.max_days_ahead is not None:
        days = service.max_days_ahead
    earliest = at + timedelta(minutes=notice)
    cutoff = business.same_day_until
    if cutoff is not None and at.astimezone(tz).time() >= cutoff:
        # Same-day bookings are closed for today: the first time left is tomorrow's.
        tomorrow = datetime.combine(today + timedelta(days=1), time(0), tzinfo=tz)
        earliest = max(earliest, tomorrow)
    return Window(earliest=earliest, last_day=today + timedelta(days=days))


def holds_time(at: datetime) -> ColumnElement[bool]:
    """Bookings that take up their time at `at`: confirmed ones, those waiting for the business
    to accept them, and pending ones whose hold hasn't run out."""
    return or_(
        Booking.status.in_((BookingStatus.CONFIRMED, BookingStatus.PENDING_APPROVAL)),
        and_(Booking.status == BookingStatus.PENDING_DEPOSIT, Booking.hold_expires_at > at),
    )


async def expire_holds(db: AsyncSession, at: datetime) -> None:
    """Free the times of pending bookings whose deposit didn't come in time, and give back the
    package session or gift card amount they held."""
    holding = await db.scalars(
        select(Booking).where(
            Booking.status == BookingStatus.PENDING_DEPOSIT,
            Booking.hold_expires_at <= at,
            or_(
                Booking.customer_package_id.is_not(None),
                Booking.gift_card_minor > 0,
                Booking.credit_minor > 0,
                Booking.coupon_code.is_not(None),
            ),
        )
    )
    for booking in holding:
        await release_credits(db, booking)
    await db.execute(
        update(Booking)
        .where(Booking.status == BookingStatus.PENDING_DEPOSIT, Booking.hold_expires_at <= at)
        .values(status=BookingStatus.EXPIRED)
    )
    # Requests the business didn't answer in its hours stop holding the time.
    unanswered = await db.scalars(
        select(Booking)
        .join(Business, Business.id == Booking.business_id)
        .where(
            Booking.status == BookingStatus.PENDING_APPROVAL,
            Business.approval_expiry_hours > 0,
            Booking.created_at
            + Business.approval_expiry_hours * literal_column("interval '1 hour'")
            <= at,
        )
    )
    for booking in unanswered:
        await release_credits(db, booking)
        booking.status = BookingStatus.EXPIRED
        booking.hold_expires_at = None
    from app.api.toolbox import free_lapsed

    await free_lapsed(db, at)


async def busy_times(
    db: AsyncSession,
    business_id: int,
    resource_ids: list[int],
    start: datetime,
    end: datetime,
    at: datetime,
    except_booking: int | None = None,
    skip_class_of: int | None = None,
) -> dict[int, list[Interval]]:
    """What takes up each resource between start and end: its bookings with their extra time,
    its time off, and the business's closures. `skip_class_of` leaves out the bookings of that
    group class service, which `class_groups` counts instead."""
    busy: dict[int, list[Interval]] = defaultdict(list)
    # A service's time before each booking (getting the room ready) is taken too.
    before = func.make_interval(0, 0, 0, 0, 0, func.coalesce(Service.buffer_before_minutes, 0))
    # And the professional's or room's own cleaning time after it.
    after = func.make_interval(0, 0, 0, 0, 0, func.coalesce(Resource.cleanup_minutes, 0))
    bookings = (
        select(Booking.resource_id, Booking.starts_at - before, Booking.blocked_until + after)
        .outerjoin(Service, Service.id == Booking.service_id)
        .outerjoin(Resource, Resource.id == Booking.resource_id)
        .where(
            Booking.resource_id.in_(resource_ids),
            Booking.starts_at - before < end,
            Booking.blocked_until + after > start,
            holds_time(at),
        )
    )
    if except_booking is not None:
        bookings = bookings.where(Booking.id != except_booking)
    if skip_class_of is not None:
        bookings = bookings.where(
            or_(Booking.class_key.is_(None), ~Booking.class_key.startswith(f"c:{skip_class_of}:"))
        )
    time_off = select(TimeOff.resource_id, TimeOff.starts_at, TimeOff.ends_at).where(
        TimeOff.resource_id.in_(resource_ids),
        TimeOff.starts_at < end,
        TimeOff.ends_at > start,
        TimeOff.pending.is_(False),
    )
    for query in (bookings, time_off):
        for resource_id, busy_start, busy_end in await db.execute(query):
            busy[resource_id].append((busy_start, busy_end))
    closures = await db.execute(
        select(Closure.starts_at, Closure.ends_at).where(
            Closure.business_id == business_id, Closure.starts_at < end, Closure.ends_at > start
        )
    )
    for closed_start, closed_end in closures:
        for resource_id in resource_ids:
            busy[resource_id].append((closed_start, closed_end))
    return busy


def class_key(service: Service, resource_id: int, starts_at: datetime) -> str | None:
    """What the bookings of one group class share; None for a service of one person at a time."""
    if service.capacity <= 1:
        return None
    return f"c:{service.id}:{resource_id}:{starts_at.astimezone(UTC).isoformat()}"


async def class_groups(
    db: AsyncSession,
    service: Service,
    resource_ids: list[int],
    start: datetime,
    end: datetime,
    at: datetime,
    except_booking: int | None = None,
) -> dict[tuple[int, datetime], tuple[datetime, int]]:
    """The group class's times already booked between start and end, by resource and start: how
    long each blocks the resource and the seats taken."""
    query = (
        select(
            Booking.resource_id,
            Booking.starts_at,
            func.max(Booking.blocked_until),
            func.sum(Booking.seats),
        )
        .where(
            Booking.resource_id.in_(resource_ids),
            Booking.class_key.startswith(f"c:{service.id}:"),
            Booking.starts_at < end,
            Booking.blocked_until > start,
            holds_time(at),
        )
        .group_by(Booking.resource_id, Booking.starts_at)
    )
    if except_booking is not None:
        query = query.where(Booking.id != except_booking)
    return {
        (resource_id, starts_at): (blocked_until, int(taken))
        for resource_id, starts_at, blocked_until, taken in await db.execute(query)
    }


async def free_slots(
    db: AsyncSession,
    business: Business,
    service: Service,
    day: date,
    resource_ids: list[int],
    at: datetime,
    except_booking: int | None = None,
    seats: int = 1,
    extra_minutes: int = 0,
) -> dict[datetime, list[int]]:
    """Each free start time on `day` for `service`, with the resources free then. For a group
    class, a time already booked counts as free while it has `seats` left. Extras with
    `extra_minutes` make the service take longer."""
    slots = await class_slots(
        db, business, service, day, resource_ids, at, except_booking, seats, extra_minutes
    )
    return {start: [resource for resource, _ in free] for start, free in slots.items()}


async def resources_with_room(
    db: AsyncSession,
    business: Business,
    resource_ids: list[int],
    day: date,
    except_booking: int | None = None,
) -> list[int]:
    """The resources open that day (inside their own dates) that haven't taken their daily
    limit on that local day, nor their weekly one that Monday to Sunday (bookings not cancelled
    or expired, from the panel too)."""
    tz = ZoneInfo(business.timezone)
    resource_ids = [
        rid
        for rid, starts, ends in await db.execute(
            select(Resource.id, Resource.available_from, Resource.available_until).where(
                Resource.id.in_(resource_ids)
            )
        )
        if (starts is None or day >= starts) and (ends is None or day <= ends)
    ]
    monday = day - timedelta(days=day.weekday())
    week_start, _ = day_bounds(monday, tz)
    week_end, _ = day_bounds(monday + timedelta(days=7), tz)
    weekly: dict[int, int] = {
        rid: limit
        for rid, limit in await db.execute(
            select(Resource.id, Resource.weekly_limit).where(
                Resource.id.in_(resource_ids), Resource.weekly_limit > 0
            )
        )
    }
    if weekly:
        week_query = (
            select(Booking.resource_id, func.count(Booking.id))
            .where(
                Booking.resource_id.in_(list(weekly)),
                Booking.starts_at >= week_start,
                Booking.starts_at < week_end,
                Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
            )
            .group_by(Booking.resource_id)
        )
        if except_booking is not None:
            week_query = week_query.where(Booking.id != except_booking)
        in_week: dict[int, int] = {rid: count for rid, count in await db.execute(week_query)}
        resource_ids = [
            rid for rid in resource_ids if rid not in weekly or in_week.get(rid, 0) < weekly[rid]
        ]
    limits: dict[int, int] = {
        rid: limit
        for rid, limit in await db.execute(
            select(Resource.id, Resource.daily_limit).where(
                Resource.id.in_(resource_ids), Resource.daily_limit > 0
            )
        )
    }
    if not limits:
        return resource_ids
    start, end = day_bounds(day, tz)
    query = (
        select(Booking.resource_id, func.count(Booking.id))
        .where(
            Booking.resource_id.in_(list(limits)),
            Booking.starts_at >= start,
            Booking.starts_at < end,
            Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
        )
        .group_by(Booking.resource_id)
    )
    if except_booking is not None:
        query = query.where(Booking.id != except_booking)
    taken: dict[int, int] = {rid: count for rid, count in await db.execute(query)}
    return [rid for rid in resource_ids if rid not in limits or taken.get(rid, 0) < limits[rid]]


async def class_slots(
    db: AsyncSession,
    business: Business,
    service: Service,
    day: date,
    resource_ids: list[int],
    at: datetime,
    except_booking: int | None = None,
    seats: int = 1,
    extra_minutes: int = 0,
) -> dict[datetime, list[tuple[int, int]]]:
    """Like `free_slots`, with the seats left on each resource (always the service's capacity,
    1 for a service of one person at a time, on a time nobody booked yet). A resource that took
    its online daily limit that day has no times."""
    tz = ZoneInfo(business.timezone)
    resource_ids = await resources_with_room(db, business, resource_ids, day, except_booking)
    hours: dict[int, list[tuple[time, time]]] = defaultdict(list)
    rows = await db.execute(
        select(WorkingHours.resource_id, WorkingHours.starts, WorkingHours.ends).where(
            WorkingHours.resource_id.in_(resource_ids), WorkingHours.weekday == day.weekday()
        )
    )
    for resource_id, starts, ends in rows:
        hours[resource_id].append((starts, ends))
    special: dict[int, list[tuple[time, time]]] = defaultdict(list)
    special_rows = await db.execute(
        select(SpecialHours.resource_id, SpecialHours.starts, SpecialHours.ends).where(
            SpecialHours.resource_id.in_(resource_ids), SpecialHours.day == day
        )
    )
    for resource_id, starts, ends in special_rows:
        special[resource_id].append((starts, ends))
    # A date with its own hours replaces the weekly ones that day.
    hours.update(special)
    start, end = day_bounds(day, tz)
    # A day's last booking can run its extra time past midnight.
    end += timedelta(minutes=service.buffer_minutes)
    is_class = service.capacity > 1
    busy = await busy_times(
        db,
        business.id,
        resource_ids,
        start,
        end,
        at,
        except_booking,
        skip_class_of=service.id if is_class else None,
    )
    groups = (
        await class_groups(db, service, resource_ids, start, end, at, except_booking)
        if is_class
        else {}
    )
    duration = timedelta(minutes=service.duration_minutes + extra_minutes)
    length = duration + timedelta(minutes=service.buffer_minutes)
    fixed = fixed_times(service)
    minutes_taken = await minutes_booked(db, business, resource_ids, day, except_booking)
    slots: dict[datetime, list[tuple[int, int]]] = defaultdict(list)
    for resource_id in resource_ids:
        resource_hours = hours.get(resource_id, [])
        resource_busy = busy.get(resource_id, [])
        limit = minutes_taken.get(resource_id)
        if limit is not None and limit[0] + duration.total_seconds() / 60 > limit[1]:
            # Their minutes for the day are taken.
            continue
        edges = [edge for interval in resource_busy for edge in interval] + [
            datetime.combine(day, clock, tzinfo=tz).astimezone(UTC)
            for range_ in resource_hours
            for clock in range_
        ]
        for slot in free_starts(
            day,
            tz,
            resource_hours,
            resource_busy,
            duration,
            timedelta(minutes=service.slot_step_minutes or business.slot_step_minutes),
            window(business, at, service),
            timedelta(minutes=service.buffer_minutes),
            timedelta(minutes=service.buffer_before_minutes),
            fixed,
        ):
            before_ = timedelta(minutes=service.buffer_before_minutes)
            if business.compact_slots and not touches(slot - before_, length + before_, edges):
                continue
            # Online, a group class may keep some of its places for the business to give.
            left = (
                min(service.capacity, service.online_capacity)
                if service.online_capacity
                else service.capacity
            )
            clash = False
            for (group_resource, group_start), (group_until, taken) in groups.items():
                if group_resource != resource_id:
                    continue
                if group_start == slot:
                    left -= taken
                elif slot < group_until and group_start < slot + length:
                    # Another time of the same class overlaps this one.
                    clash = True
            if not clash and left >= seats and starts_in_window(service, slot, tz):
                slots[slot].append((resource_id, left))
    if business.max_parallel > 0 and slots:
        slots = await _within_parallel(db, business, slots, length, except_booking)
    if business.look_busy_percent > 0 and except_booking is None:
        slots = {
            slot: free
            for slot, free in slots.items()
            if not look_busy(f"{business.id}:{slot.isoformat()}", business.look_busy_percent)
        }
    ordered = dict(sorted(slots.items()))
    if service.first_slot_only and ordered:
        first = next(iter(ordered))
        return {first: ordered[first]}
    return ordered


def fixed_times(service: Service) -> list[time]:
    """The service's fixed start times, as clock times; empty when it has none."""
    found: list[time] = []
    for text_ in service.fixed_times:
        try:
            found.append(time.fromisoformat(text_))
        except ValueError:
            continue
    return sorted(found)


async def minutes_booked(
    db: AsyncSession,
    business: Business,
    resource_ids: list[int],
    day: date,
    except_booking: int | None = None,
) -> dict[int, tuple[float, int]]:
    """For the resources with a limit of minutes a day: the minutes booked that day (not
    cancelled or expired) and the limit."""
    limits = {
        rid: limit
        for rid, limit in await db.execute(
            select(Resource.id, Resource.daily_minutes).where(
                Resource.id.in_(resource_ids), Resource.daily_minutes > 0
            )
        )
    }
    if not limits:
        return {}
    start, end = day_bounds(day, ZoneInfo(business.timezone))
    query = select(Booking.resource_id, Booking.starts_at, Booking.ends_at).where(
        Booking.resource_id.in_(list(limits)),
        Booking.starts_at >= start,
        Booking.starts_at < end,
        Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
    )
    if except_booking is not None:
        query = query.where(Booking.id != except_booking)
    taken: dict[int, float] = defaultdict(float)
    for rid, starts, ends in await db.execute(query):
        taken[rid] += (ends - starts).total_seconds() / 60
    return {rid: (taken.get(rid, 0.0), limit) for rid, limit in limits.items()}


async def _within_parallel(
    db: AsyncSession,
    business: Business,
    slots: dict[datetime, list[tuple[int, int]]],
    length: timedelta,
    except_booking: int | None,
) -> dict[datetime, list[tuple[int, int]]]:
    """The times that leave room under the business's most bookings at once (a group class at
    one time counts once), counting every booking that overlaps the whole time."""
    first, last = min(slots), max(slots) + length
    query = select(Booking.resource_id, Booking.starts_at, Booking.ends_at).where(
        Booking.business_id == business.id,
        Booking.status.in_(ACTIVE_STATUSES),
        Booking.starts_at < last,
        Booking.ends_at > first,
    )
    if except_booking is not None:
        query = query.where(Booking.id != except_booking)
    taken = {(r, s, e) for r, s, e in (await db.execute(query)).all()}
    return {
        slot: free
        for slot, free in slots.items()
        if sum(1 for _, s, e in taken if s < slot + length and e > slot) < business.max_parallel
    }


def starts_in_window(service: Service, slot: datetime, tz: ZoneInfo) -> bool:
    """Whether the service can start then online: within its start times, when it has them."""
    clock = slot.astimezone(tz).time().replace(tzinfo=None)
    if service.starts_from is not None and clock < service.starts_from:
        return False
    return not (service.starts_until is not None and clock > service.starts_until)


async def check_days_between(
    db: AsyncSession, service: Service, customer: Customer, starts_at: datetime
) -> None:
    """409 too_soon when the service needs some days between one visit and the next and the
    customer has another of it (not cancelled or expired) closer than that."""
    if service.min_days_between <= 0:
        return
    gap = timedelta(days=service.min_days_between)
    near = await db.scalar(
        select(Booking.id)
        .where(
            Booking.customer_id == customer.id,
            Booking.service_id == service.id,
            Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
            Booking.starts_at > starts_at - gap,
            Booking.starts_at < starts_at + gap,
        )
        .limit(1)
    )
    if near is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_soon")


async def bookable_service(
    db: AsyncSession, business: Business, service_id: int, online_only: bool = True
) -> Service:
    """An active service of the business; with `online_only`, one customers can book
    themselves (not one the team only books from the panel). 404 service_not_found."""
    service = await db.scalar(
        select(Service)
        .where(Service.id == service_id, Service.business_id == business.id, Service.is_active)
        .options(selectinload(Service.resources))
    )
    if service is None or (online_only and not service.online):
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
    return service


def active_resource_ids(service: Service, resource_id: int | None) -> list[int]:
    """The resources that take the service online: active, and not only for the panel."""
    ids = [resource.id for resource in service.resources if resource.is_active and resource.online]
    if resource_id is not None:
        if resource_id not in ids:
            raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
        return [resource_id]
    return ids


async def pick_resource(
    db: AsyncSession,
    business: Business,
    service: Service,
    starts_at: datetime,
    resource_id: int | None,
    at: datetime,
    except_booking: int | None = None,
    seats: int = 1,
    extra_minutes: int = 0,
) -> int:
    """The resource that takes a booking at `starts_at`: the one asked for, or the first free.
    422 slot_unavailable when that time isn't one of the free ones (for a group class, when it
    hasn't `seats` left)."""
    starts_at = starts_at.astimezone(UTC)
    day = starts_at.astimezone(ZoneInfo(business.timezone)).date()
    slots = await free_slots(
        db,
        business,
        service,
        day,
        active_resource_ids(service, resource_id),
        at,
        except_booking,
        seats,
        extra_minutes,
    )
    free = slots.get(starts_at)
    if not free:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "slot_unavailable")
    if resource_id is None and business.balance_team and len(free) > 1:
        return await least_busy(db, business, free, day)
    return free[0]


async def least_busy(
    db: AsyncSession, business: Business, resource_ids: list[int], day: date
) -> int:
    """Of these resources, the one with the fewest bookings that day (not cancelled or
    expired); the first of them on a tie."""
    start, end = day_bounds(day, ZoneInfo(business.timezone))
    counts: dict[int, int] = {
        rid: count
        for rid, count in await db.execute(
            select(Booking.resource_id, func.count(Booking.id))
            .where(
                Booking.resource_id.in_(resource_ids),
                Booking.starts_at >= start,
                Booking.starts_at < end,
                Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
            )
            .group_by(Booking.resource_id)
        )
    }
    return min(resource_ids, key=lambda rid: (counts.get(rid, 0), resource_ids.index(rid)))


async def customer_for(db: AsyncSession, business: Business, data: CustomerIn) -> Customer:
    """The business's customer with that phone, updated with the name and email given, or a new
    one."""
    customer = await db.scalar(
        select(Customer).where(Customer.business_id == business.id, Customer.phone == data.phone)
    )
    if customer is None:
        customer = Customer(business_id=business.id, phone=data.phone, full_name=data.full_name)
        db.add(customer)
    customer.full_name = data.full_name
    if data.email:
        customer.email = data.email
    if data.birth_month and data.birth_day and customer.birth_month is None:
        customer.birth_month = data.birth_month
        customer.birth_day = data.birth_day
    if data.accepts_marketing is not None and data.accepts_marketing != customer.accepts_marketing:
        customer.accepts_marketing = data.accepts_marketing
        customer.marketing_consent_at = now() if data.accepts_marketing else None
    await db.flush()
    return customer


def answers_for(service: Service, answers: list[str]) -> list[dict[str, str]]:
    """The service's questions paired with the customer's answers; 422 missing_answer when a
    required one is empty."""
    return pair_answers(service.questions, answers)


def pair_answers(questions: list[dict[str, Any]], answers: list[str]) -> list[dict[str, str]]:
    """Questions (a service's or a form's) paired with the answers, each checked by its kind."""
    paired = []
    for index, question in enumerate(questions):
        answer = answers[index].strip() if index < len(answers) else ""
        if question.get("required") and not answer and not question.get("new_only"):
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "missing_answer")
        kind = question.get("kind", "text")
        raw_options = question.get("options") or []
        options = [str(o) for o in raw_options] if isinstance(raw_options, list) else []
        if answer and kind == "yes_no" and answer not in ("Sí", "No"):
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_answer")
        if answer and kind == "choice" and options and answer not in options:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_answer")
        if answer and kind == "number":
            try:
                float(answer.replace(",", "."))
            except ValueError:
                raise HTTPException(
                    status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_answer"
                ) from None
        paired.append({"question": str(question["label"]), "answer": answer[:300]})
    return paired


async def take_seats(
    db: AsyncSession,
    service: Service,
    resource_id: int,
    starts_at: datetime,
    seats: int,
    at: datetime,
    except_booking: int | None = None,
) -> str | None:
    """Check there's room for `seats` people and return the class key to book with. 422
    one_seat when a service of one person at a time is booked for more; 409 class_full when the
    class has no room. Holds a lock on the class until the transaction ends, so two customers
    can't take the last seat at once."""
    key = class_key(service, resource_id, starts_at)
    if key is None:
        if seats != 1:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "one_seat")
        return None
    await db.execute(select(func.pg_advisory_xact_lock(func.hashtext(key))))
    taken = select(func.coalesce(func.sum(Booking.seats), 0)).where(
        Booking.class_key == key, holds_time(at)
    )
    if except_booking is not None:
        taken = taken.where(Booking.id != except_booking)
    if (await db.scalar(taken) or 0) + seats > service.capacity:
        raise HTTPException(status.HTTP_409_CONFLICT, "class_full")
    return key


def new_manage_token() -> str:
    return secrets.token_urlsafe(24)


async def save_booking(db: AsyncSession) -> None:
    """Flush, turning a clash with another active booking (two customers booking the same time
    at once) into 409 slot_taken."""
    try:
        await db.flush()
    except IntegrityError as error:
        await db.rollback()
        if "ex_bookings_no_overlap" in str(error.orig):
            raise HTTPException(status.HTTP_409_CONFLICT, "slot_taken") from None
        raise


async def start_checkout(
    db: AsyncSession,
    settings: Settings,
    provider: PaymentProvider,
    business: Business,
    booking: Booking,
    service_name: str,
    token: str | None,
) -> Payment:
    """A new payment attempt for the booking's deposit, and where to pay it. Without the
    customer's token (when the business accepts a booking), paying sends them to the booking web's
    start."""
    assert booking.hold_expires_at is not None
    reference = secrets.token_urlsafe(16)
    back_url = manage_url(settings, token) if token else settings.public_web_url
    # A gift card may have paid part of the deposit already.
    amount = booking.deposit_minor - booking.gift_card_minor - booking.credit_minor
    what = "Pago total" if booking.paid_in_full else "Seña"
    request = CheckoutRequest(
        reference=reference,
        title=f"{what}: {service_name} en {business.name}",
        amount_minor=amount,
        currency=booking.currency,
        back_url=back_url,
        notification_url=f"{settings.public_api_url.rstrip('/')}/api/payments/{provider.name}",
        expires_at=booking.hold_expires_at,
    )
    try:
        checkout_url = await provider.create_checkout(request)
    except Exception:
        logger.exception("could not start a checkout with %s", provider.name)
        await db.rollback()
        raise HTTPException(status.HTTP_502_BAD_GATEWAY, "payment_unavailable") from None
    if provider.name == "mock":
        # The mock checkout page needs to know where to send the customer back.
        checkout_url = f"{checkout_url}?volver={quote(back_url, safe='')}"
    payment = Payment(
        booking_id=booking.id,
        provider=provider.name,
        reference=reference,
        amount_minor=amount,
        currency=booking.currency,
        checkout_url=checkout_url,
    )
    db.add(payment)
    await db.flush()
    return payment


async def create_online_booking(
    db: AsyncSession,
    settings: Settings,
    provider: PaymentProvider,
    business: Business,
    service: Service,
    resource_id: int,
    starts_at: datetime,
    customer: Customer,
    note: str,
    at: datetime,
    answers: list[dict[str, str]] | None = None,
    credits: Credits | None = None,
    seats: int = 1,
    pricing: Pricing | None = None,
    pay_in_full: bool = False,
    must_pay_deposit: bool = False,
    came_before: bool = False,
    referral_percent: int = 0,
    extra_deposit_percent: int = 0,
) -> tuple[Booking, str, Payment | None]:
    """A booking from the public page: confirmed at once when nothing is left to pay (no
    deposit, a trusted customer, a package session, or a gift card that covers it), otherwise
    pending, holding its time while the customer pays.

    The price is per person: the service's, changed by a price rule for that time, plus the
    extras. A coupon lowers it, and the deposit is worked out from what's left. With
    `pay_in_full` the customer pays the whole price online instead (a package session still
    pays it all). With `must_pay_deposit` (too many no-shows) the customer pays the service's
    deposit even if trusted, or half the price where the service takes none."""
    credits = credits or Credits()
    pricing = pricing or Pricing(base_minor=service.price_minor)
    token = new_manage_token()
    key = await take_seats(db, service, resource_id, starts_at, seats, at)
    full_price = pricing.per_person_minor * seats
    discount = credits.coupon.discount(full_price) if credits.coupon else 0
    if referral_percent > 0:
        discount += ((full_price - discount) * referral_percent + 50) // 100
    if pay_in_full and credits.package is None:
        discount += full_payment_discount(business, full_price - discount)
    price = full_price - discount
    if credits.package:
        deposit = 0
    elif pay_in_full:
        deposit = price
    elif must_pay_deposit:
        deposit = service.deposit_minor(price, seats) or price // 2
    elif customer.trusted or (service.deposit_first_visit_only and came_before):
        deposit = 0
    else:
        deposit = service.deposit_minor(price, seats)
    if extra_deposit_percent > 0 and credits.package is None and not pay_in_full:
        # More of the price up front for those who missed bookings before.
        deposit = min(price, deposit + (price * extra_deposit_percent + 50) // 100)
    from_card = min(credits.gift_card.balance_minor, deposit) if credits.gift_card else 0
    # Their credit at the business pays what the gift card didn't.
    from_credit = min(max(0, customer.credit_minor), deposit - from_card)
    owed = deposit - from_card - from_credit
    customer.credit_minor -= from_credit
    if credits.coupon:
        credits.coupon.uses += 1
    if credits.package:
        credits.package.sessions_left -= 1
    if credits.gift_card:
        credits.gift_card.balance_minor -= from_card
    starts_at = starts_at.astimezone(UTC)
    ends_at = starts_at + timedelta(minutes=service.duration_minutes + pricing.extra_minutes)
    if (business.requires_approval or service.requires_approval) and not (
        (business.trusted_skip_approval and customer.trusted)
        or (business.returning_skip_approval and came_before)
    ):
        status_ = BookingStatus.PENDING_APPROVAL
    else:
        status_ = BookingStatus.PENDING_DEPOSIT if owed else BookingStatus.CONFIRMED
    holds = status_ == BookingStatus.PENDING_DEPOSIT
    booking = Booking(
        business_id=business.id,
        service_id=service.id,
        resource_id=resource_id,
        customer_id=customer.id,
        starts_at=starts_at,
        ends_at=ends_at,
        blocked_until=ends_at + timedelta(minutes=service.buffer_minutes),
        status=status_,
        source=BookingSource.ONLINE,
        price_minor=price,
        discount_minor=discount,
        coupon_code=credits.coupon.code if credits.coupon else None,
        customer_package_id=credits.package.id if credits.package else None,
        gift_card_id=credits.gift_card.id if credits.gift_card and from_card else None,
        gift_card_minor=from_card,
        credit_minor=from_credit,
        deposit_minor=deposit,
        deposit_paid=deposit > 0 and owed == 0,
        currency=business.currency,
        hold_expires_at=at + timedelta(minutes=business.deposit_hold_minutes) if holds else None,
        manage_token_hash=hash_token(token),
        note=note,
        answers=answers or [],
        seats=seats,
        class_key=key,
        extras=pricing.snapshot(),
        extra_minutes=pricing.extra_minutes,
        adjustment_minor=pricing.adjustment_minor * seats,
        paid_in_full=pay_in_full and deposit > 0,
    )
    db.add(booking)
    await save_booking(db)
    payment = None
    if holds:
        payment = await start_checkout(
            db, settings, provider, business, booking, service.name, token
        )
    return booking, token, payment


async def rest_due(db: AsyncSession, booking: Booking) -> int:
    """What's left to pay of the price: less what was paid online, with a gift card or at the
    business. Nothing for a booking a package session paid."""
    if booking.customer_package_id is not None:
        return 0
    online = await db.scalar(
        select(func.coalesce(func.sum(Payment.amount_minor), 0)).where(
            Payment.booking_id == booking.id, Payment.status == PaymentStatus.APPROVED
        )
    )
    paid = (
        int(online or 0)
        + booking.gift_card_minor
        + booking.credit_minor
        + booking.counter_paid_minor
    )
    return max(0, booking.price_minor - paid)


def can_pay_rest(business: Business, booking: Booking, due: int, at: datetime) -> bool:
    """The rest can be paid online on a confirmed booking that hasn't started, where the business
    takes whole payments online."""
    return (
        business.allow_full_payment
        and booking.status == BookingStatus.CONFIRMED
        and due > 0
        and booking.starts_at > at
    )


async def start_rest_checkout(
    db: AsyncSession,
    settings: Settings,
    provider: PaymentProvider,
    business: Business,
    booking: Booking,
    service_name: str,
    token: str,
    amount: int,
) -> Payment:
    """A checkout for what's left after the deposit, open until the booking starts."""
    reference = secrets.token_urlsafe(16)
    back_url = manage_url(settings, token)
    request = CheckoutRequest(
        reference=reference,
        title=f"Resto: {service_name} en {business.name}",
        amount_minor=amount,
        currency=booking.currency,
        back_url=back_url,
        notification_url=f"{settings.public_api_url.rstrip('/')}/api/payments/{provider.name}",
        expires_at=booking.starts_at,
    )
    try:
        checkout_url = await provider.create_checkout(request)
    except Exception:
        logger.exception("could not start a checkout with %s", provider.name)
        await db.rollback()
        raise HTTPException(status.HTTP_502_BAD_GATEWAY, "payment_unavailable") from None
    if provider.name == "mock":
        checkout_url = f"{checkout_url}?volver={quote(back_url, safe='')}"
    payment = Payment(
        booking_id=booking.id,
        provider=provider.name,
        reference=reference,
        amount_minor=amount,
        currency=booking.currency,
        checkout_url=checkout_url,
        kind=PaymentKind.REST,
    )
    db.add(payment)
    await db.flush()
    return payment


def change_deadline(business: Business, booking: Booking, service: Service) -> datetime:
    """The last moment the customer can cancel or move the booking: the service's own hours
    before the start, or the business's."""
    hours = business.cancel_until_hours
    if service.cancel_until_hours is not None:
        hours = service.cancel_until_hours
    return booking.starts_at - timedelta(hours=hours)


def can_change(business: Business, booking: Booking, service: Service, at: datetime) -> bool:
    return booking.status in ACTIVE_STATUSES and at <= change_deadline(business, booking, service)


def full_payment_discount(business: Business, price_minor: int) -> int:
    """What paying the whole price online takes off, rounded half up; 0 where the business
    gives nothing."""
    if not business.allow_full_payment or business.full_payment_discount_percent <= 0:
        return 0
    return (price_minor * business.full_payment_discount_percent + 50) // 100


async def public_view(db: AsyncSession, booking: Booking, at: datetime) -> PublicBookingRead:
    business = await db.get_one(Business, booking.business_id)
    service = await db.get_one(Service, booking.service_id)
    resource = await db.get_one(Resource, booking.resource_id)
    customer = await db.get_one(Customer, booking.customer_id)
    from app.api.growth import can_redeem, location_of

    place = await location_of(db, booking.resource_id)
    checkout_url = None
    if booking.status == BookingStatus.PENDING_DEPOSIT and not booking.deposit_paid:
        checkout_url = await db.scalar(
            select(Payment.checkout_url)
            .where(
                Payment.booking_id == booking.id,
                Payment.status == PaymentStatus.PENDING,
                Payment.kind == PaymentKind.DEPOSIT,
            )
            .order_by(Payment.id.desc())
            .limit(1)
        )
    stamps, _ = card(business, await completed_visits(db, customer), customer.rewards_used)
    suggested = (
        await db.get(Service, service.suggest_service_id) if service.suggest_service_id else None
    )
    if suggested is not None and not (suggested.is_active and suggested.online):
        suggested = None
    due = await rest_due(db, booking)
    payable = can_pay_rest(business, booking, due, at)
    member = await active_membership(db, customer.id, local_day(business, at))
    rest_url = (
        await db.scalar(
            select(Payment.checkout_url)
            .where(
                Payment.booking_id == booking.id,
                Payment.status == PaymentStatus.PENDING,
                Payment.kind == PaymentKind.REST,
                Payment.amount_minor == due,
            )
            .order_by(Payment.id.desc())
            .limit(1)
        )
        if payable
        else None
    )
    visits = await db.scalar(
        select(func.count(Booking.id)).where(
            Booking.customer_id == customer.id,
            Booking.status == BookingStatus.COMPLETED,
            Booking.starts_at < booking.starts_at,
        )
    )
    package_left = (
        await db.scalar(
            select(CustomerPackage.sessions_left).where(
                CustomerPackage.id == booking.customer_package_id
            )
        )
        if booking.customer_package_id
        else None
    )
    photos = list(
        await db.scalars(select(BookingPhoto.kind).where(BookingPhoto.booking_id == booking.id))
    )
    earlier = await db.scalar(
        select(WaitlistEntry.id).where(WaitlistEntry.booking_id == booking.id).limit(1)
    )
    from app.api.flows import delay_for, pending_forms, visit_photos
    from app.api.toolbox import tier_of, year_spent

    tier, tier_percent = (
        tier_of(business, await year_spent(db, customer.id, at))
        if business.tier_silver_minor or business.tier_gold_minor
        else ("", 0)
    )
    return PublicBookingRead(
        tier=tier,
        tier_percent=tier_percent,
        refunded_minor=booking.refunded_minor,
        ask_nps=business.ask_nps,
        points=customer.points if business.points_per_thousand > 0 else 0,
        point_value_minor=business.point_value_minor if business.points_per_thousand > 0 else 0,
        can_redeem_points=business.points_per_thousand > 0 and can_redeem(business, customer),
        credit_minor_left=customer.credit_minor,
        location_name=place.name if place else "",
        location_address=place.address if place else "",
        location_note=place.note if place else "",
        pending_forms=await pending_forms(db, booking),
        visit_photos=await visit_photos(db, booking),
        delay_minutes=delay_for(business, booking, at),
        visit_number=(visits or 0) + 1,
        package_sessions_left=package_left,
        photos=len(photos),
        transfer_sent=PhotoKind.TRANSFER in photos,
        online_tip_minor=booking.online_tip_minor,
        open_spots=booking.open_spots,
        open_note=booking.open_note,
        products=booking.products,
        zone=booking.zone,
        waiting_earlier=earlier is not None,
        deletion_requested=customer.deletion_requested_at is not None,
        website=business.website,
        prepare_text=service.prepare_text,
        access_need=booking.access_need,
        on_the_way_at=booking.on_the_way_at,
        debt_minor=await debt_of(db, customer.id),
        cancel_fee_minor=cancel_fee(business, booking, at)
        if booking.status in ACTIVE_STATUSES
        else 0,
        membership_name=member[1].name if member else "",
        included_left=await included_left(
            db, business, member[0], member[1], local_day(business, booking.starts_at)
        )
        if member
        else 0,
        contact_preference=customer.contact_preference,
        rest_due_minor=due,
        can_pay_rest=payable,
        rest_checkout_url=rest_url,
        loyalty_stamps=stamps,
        loyalty_visits=business.loyalty_visits,
        loyalty_reward=business.loyalty_reward,
        transfer_info=business.transfer_info if due > 0 else "",
        suggested_service_id=suggested.id if suggested else None,
        suggested_service_name=suggested.name if suggested else "",
        credit_minor=booking.credit_minor,
        proposed_starts_at=booking.proposed_starts_at,
        referral_code=customer.referral_code if business.referral_percent > 0 else "",
        referral_percent=business.referral_percent,
        timezone=business.timezone,
        business_name=business.name,
        business_slug=business.slug,
        service_id=service.id,
        service_name=service.name,
        resource_id=resource.id,
        resource_name=resource.name,
        customer_name=customer.full_name,
        status=booking.status,
        starts_at=booking.starts_at,
        ends_at=booking.ends_at,
        price_minor=booking.price_minor,
        seats=booking.seats,
        deposit_minor=booking.deposit_minor,
        currency=booking.currency,
        deposit_paid=booking.deposit_paid,
        refund_due=booking.refund_due,
        hold_expires_at=booking.hold_expires_at,
        checkout_url=checkout_url,
        can_change=can_change(business, booking, service, at),
        change_until=change_deadline(business, booking, service),
        attendance_confirmed_at=booking.attendance_confirmed_at,
        arrived_at=booking.arrived_at,
        cancel_reason=booking.cancel_reason,
        meeting_url=service.meeting_url if booking.status in ACTIVE_STATUSES else "",
        customer_address=booking.customer_address,
        business_address=business.address,
        customer_public_note=customer.public_note,
        attendee_name=booking.attendee_name,
        note=booking.note,
        late_minutes=booking.late_minutes,
        moves_left=max(0, business.max_moves - booking.move_count) if business.max_moves else None,
        refund_if_cancelled=booking.deposit_paid
        and refund_on_cancel(business, booking, at, service),
        customer_note=service.customer_note,
        discount_minor=booking.discount_minor,
        gift_card_minor=booking.gift_card_minor,
        paid_with_package=booking.customer_package_id is not None,
        extras=[BookedExtraRead.model_validate(item) for item in booking.extras],
        adjustment_minor=booking.adjustment_minor,
        paid_in_full=booking.paid_in_full,
        review_rating=await db.scalar(select(Review.rating).where(Review.booking_id == booking.id)),
        code=booking.code,
        google_review_url=business.google_review_url,
        arrive_early_minutes=service.arrive_early_minutes,
        messages_off=customer.no_messages,
    )


async def apply_payment(
    db: AsyncSession, settings: Settings, result: PaymentResult
) -> Payment | None:
    """What the provider reported about a payment, applied once however many times it's told.

    An approved deposit confirms its booking. If the hold ran out first and someone else took the
    time, the booking stays expired and the deposit is marked to give back."""
    payment = await db.scalar(
        select(Payment).where(Payment.reference == result.reference).with_for_update()
    )
    if payment is None:
        return None
    if payment.status != PaymentStatus.PENDING:
        return payment
    if result.status == PaymentStatus.PENDING:
        return payment
    payment.provider_payment_id = result.provider_payment_id
    if result.status == PaymentStatus.APPROVED and (
        result.amount_minor < payment.amount_minor or result.currency != payment.currency
    ):
        logger.warning("payment %s approved for a different amount", payment.reference)
        payment.status = PaymentStatus.REJECTED
        await db.commit()
        return payment
    payment.status = result.status
    if result.status == PaymentStatus.APPROVED:
        booking = await db.scalar(
            select(Booking).where(Booking.id == payment.booking_id).with_for_update()
        )
        assert booking is not None
        booking.deposit_paid = True
        before = booking.status
        full = False
        if booking.class_key is not None and booking.status == BookingStatus.EXPIRED:
            # A late payment gets its class seats back only while the class has room.
            service = await db.get_one(Service, booking.service_id)
            try:
                await take_seats(
                    db,
                    service,
                    booking.resource_id,
                    booking.starts_at,
                    booking.seats,
                    now(),
                    except_booking=booking.id,
                )
            except HTTPException:
                full = True
        if full:
            booking.refund_due = True
        elif booking.status in (BookingStatus.PENDING_DEPOSIT, BookingStatus.EXPIRED):
            try:
                async with db.begin_nested():
                    booking.status = BookingStatus.CONFIRMED
                    booking.hold_expires_at = None
            except IntegrityError:
                await db.refresh(booking)
                booking.status = BookingStatus.EXPIRED
                booking.refund_due = True
        elif booking.status == BookingStatus.CANCELLED:
            booking.refund_due = True
        await booking_changed(db, settings, booking, before, now())
    await db.commit()
    return payment


async def no_show_count(db: AsyncSession, customer: Customer) -> int:
    """How many of the customer's bookings ended as no-shows."""
    count = await db.scalar(
        select(func.count())
        .select_from(Booking)
        .where(Booking.customer_id == customer.id, Booking.status == BookingStatus.NO_SHOW)
    )
    return count or 0


async def no_show_rule_for(
    db: AsyncSession, business: Business, customer: Customer
) -> NoShowRule | None:
    """The rule a customer falls under for their no-shows, if any. Where the business says so,
    their own cancellations less than 24 hours before count too."""
    if business.no_show_limit <= 0:
        return None
    count = await no_show_count(db, customer)
    if business.late_cancels_count:
        count += (
            await db.scalar(
                select(func.count(Booking.id)).where(
                    Booking.customer_id == customer.id,
                    Booking.status == BookingStatus.CANCELLED,
                    Booking.cancelled_by == CancelledBy.CUSTOMER,
                    Booking.cancelled_at.is_not(None),
                    Booking.starts_at - Booking.cancelled_at < timedelta(hours=24),
                )
            )
            or 0
        )
    if count < business.no_show_limit:
        return None
    return business.no_show_rule


async def check_booking_limit(
    db: AsyncSession, business: Business, customer: Customer, at: datetime
) -> None:
    """409 too_many_bookings when the customer already has as many upcoming bookings as the
    business takes online from one person. The business itself can always add more."""
    if business.max_active_bookings <= 0:
        return
    upcoming = await db.scalar(
        select(func.count())
        .select_from(Booking)
        .where(
            Booking.customer_id == customer.id,
            Booking.status.in_(ACTIVE_STATUSES),
            Booking.starts_at >= at,
        )
    )
    if (upcoming or 0) >= business.max_active_bookings:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_bookings")


async def came_before(db: AsyncSession, customer: Customer) -> bool:
    """Whether the customer has an attended booking at the business."""
    came = await db.scalar(
        select(Booking.id)
        .where(Booking.customer_id == customer.id, Booking.status == BookingStatus.COMPLETED)
        .limit(1)
    )
    return came is not None


def refund_on_cancel(
    business: Business, booking: Booking, at: datetime, service: Service | None = None
) -> bool:
    """Whether a customer cancelling at `at` gets the paid deposit back: always, unless the
    service's deposit never comes back or the business keeps it from that many hours before the
    start."""
    if service is not None and service.deposit_non_refundable:
        return False
    if business.refund_until_hours <= 0:
        return True
    return at <= booking.starts_at - timedelta(hours=business.refund_until_hours)


async def check_one_per_day(
    db: AsyncSession, business: Business, customer: Customer, starts_at: datetime
) -> None:
    """409 one_per_day when the customer already has a booking that local day (not cancelled or
    expired)."""
    day = starts_at.astimezone(ZoneInfo(business.timezone)).date()
    start, end = day_bounds(day, ZoneInfo(business.timezone))
    taken = await db.scalar(
        select(Booking.id)
        .where(
            Booking.customer_id == customer.id,
            Booking.starts_at >= start,
            Booking.starts_at < end,
            Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
        )
        .limit(1)
    )
    if taken is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "one_per_day")


async def check_online_caps(
    db: AsyncSession,
    business: Business,
    service: Service,
    customer: Customer,
    starts_at: datetime,
) -> None:
    """409 business_day_full when the business took its online bookings for that local day (all
    services, only online ones count); 409 week_limit when the customer already has the
    service's weekly most that week, Monday to Sunday (not cancelled or expired); 409
    month_limit when they have the business's monthly most of online bookings that month."""
    tz = ZoneInfo(business.timezone)
    day = starts_at.astimezone(tz).date()
    lasting = Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED))
    if business.daily_online_limit > 0:
        start, end = day_bounds(day, tz)
        taken = await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.business_id == business.id,
                Booking.source == BookingSource.ONLINE,
                Booking.starts_at >= start,
                Booking.starts_at < end,
                lasting,
            )
        )
        if (taken or 0) >= business.daily_online_limit:
            raise HTTPException(status.HTTP_409_CONFLICT, "business_day_full")
    if service.max_per_week > 0:
        monday = day - timedelta(days=day.weekday())
        start, _ = day_bounds(monday, tz)
        end, _ = day_bounds(monday + timedelta(days=7), tz)
        booked = await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.customer_id == customer.id,
                Booking.service_id == service.id,
                Booking.starts_at >= start,
                Booking.starts_at < end,
                lasting,
            )
        )
        if (booked or 0) >= service.max_per_week:
            raise HTTPException(status.HTTP_409_CONFLICT, "week_limit")
    if business.weekly_limit > 0:
        monday = day - timedelta(days=day.weekday())
        start, _ = day_bounds(monday, tz)
        end, _ = day_bounds(monday + timedelta(days=7), tz)
        booked = await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.customer_id == customer.id,
                Booking.source == BookingSource.ONLINE,
                Booking.starts_at >= start,
                Booking.starts_at < end,
                lasting,
            )
        )
        if (booked or 0) >= business.weekly_limit:
            raise HTTPException(status.HTTP_409_CONFLICT, "business_week_limit")
    if business.monthly_limit > 0:
        first = day.replace(day=1)
        start, _ = day_bounds(first, tz)
        end, _ = day_bounds((first + timedelta(days=32)).replace(day=1), tz)
        booked = await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.customer_id == customer.id,
                Booking.source == BookingSource.ONLINE,
                Booking.starts_at >= start,
                Booking.starts_at < end,
                lasting,
            )
        )
        if (booked or 0) >= business.monthly_limit:
            raise HTTPException(status.HTTP_409_CONFLICT, "month_limit")


async def check_first_visit(db: AsyncSession, service: Service, customer: Customer) -> None:
    """403 new_customers_only when the service is for a first visit and the customer already
    has a booking at the business that wasn't cancelled or expired; 403 returning_only when it's
    for customers who came before and they never came (no attended booking)."""
    if service.returning_only and not await came_before(db, customer):
        raise HTTPException(status.HTTP_403_FORBIDDEN, "returning_only")
    if not service.new_customers_only or customer.id is None:
        return
    earlier = await db.scalar(
        select(Booking.id)
        .where(
            Booking.customer_id == customer.id,
            Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
        )
        .limit(1)
    )
    if earlier is not None:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "new_customers_only")


def offered_on(service: Service, day: date) -> bool:
    """Whether the day is inside the service's dates, when it has them."""
    if service.available_from is not None and day < service.available_from:
        return False
    return not (service.available_until is not None and day > service.available_until)


async def day_is_full(
    db: AsyncSession,
    business: Business,
    service: Service,
    day: date,
    except_booking: int | None = None,
) -> bool:
    """Whether the service takes no more online bookings on that local day: it isn't offered
    that weekday, or it already took its daily limit (bookings not cancelled or expired, from
    the panel too)."""
    if service.weekdays and day.weekday() not in service.weekdays:
        return True
    if day.weekday() in business.walk_in_weekdays:
        return True
    if not offered_on(service, day):
        return True
    if service.daily_limit <= 0:
        return False
    start, end = day_bounds(day, ZoneInfo(business.timezone))
    query = select(func.count(Booking.id)).where(
        Booking.service_id == service.id,
        Booking.starts_at >= start,
        Booking.starts_at < end,
        Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
    )
    if except_booking is not None:
        query = query.where(Booking.id != except_booking)
    taken = await db.scalar(query) or 0
    return taken >= service.daily_limit


async def check_daily_limit(
    db: AsyncSession,
    business: Business,
    service: Service,
    starts_at: datetime,
    except_booking: int | None = None,
) -> None:
    """409 day_not_offered when the service isn't offered that weekday, day_full when it has
    no room left online that day."""
    day = starts_at.astimezone(ZoneInfo(business.timezone)).date()
    if (service.weekdays and day.weekday() not in service.weekdays) or not offered_on(service, day):
        raise HTTPException(status.HTTP_409_CONFLICT, "day_not_offered")
    if day.weekday() in business.walk_in_weekdays:
        raise HTTPException(status.HTTP_409_CONFLICT, "walk_ins_only")
    if await day_is_full(db, business, service, day, except_booking):
        raise HTTPException(status.HTTP_409_CONFLICT, "day_full")
