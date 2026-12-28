"""The panel's front desk: the walk-in line, quotes, messages to the team, asking tomorrow's
customers to confirm, anniversaries, deleting customers' data, the photos customers attach,
starting and finishing a visit, the team's clock, moving a payment to another professional and
bringing services in from a CSV."""

import csv
import io
import secrets
from collections import defaultdict
from datetime import date, datetime, timedelta
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, Response, status
from pydantic import BaseModel, Field
from sqlalchemy import func, select, update
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.auth import CurrentUser, DbSession, OwnerUser
from app.availability import day_bounds
from app.bookings import now
from app.club import owner_summaries
from app.models import (
    ACTIVE_STATUSES,
    Booking,
    BookingPhoto,
    BookingStatus,
    Business,
    CounterPayment,
    Customer,
    Notification,
    NotificationKind,
    PriceQuote,
    QueueEntry,
    QueueStatus,
    Resource,
    Role,
    Service,
    StaffMessage,
    TimeClock,
    User,
)
from app.notify import called, queue, staff_message, when
from app.schemas import (
    AnniversaryRead,
    BookingRead,
    ClockEntryRead,
    ClockMonthRead,
    ClockPersonRead,
    DayPick,
    EraseInactive,
    ErrorRead,
    PaymentReassign,
    PhotoRead,
    PriceQuoteCreate,
    PriceQuoteRead,
    QueueEntryRead,
    SentCount,
    ServicesImported,
    StaffMessageRead,
)
from app.walkins import arrange, move, notify_next

router = APIRouter(tags=["front desk"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}
CODE_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"


async def _business(db: AsyncSession, user: User) -> Business:
    return await db.get_one(Business, user.business_id)


async def _booking(db: AsyncSession, user: User, booking_id: int) -> Booking:
    booking = await db.scalar(
        select(Booking).where(Booking.id == booking_id, Booking.business_id == user.business_id)
    )
    if booking is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "booking_not_found")
    return booking


# The walk-in line


@router.get("/api/queue")
async def list_queue(user: CurrentUser, db: DbSession) -> list[QueueEntryRead]:
    """Today's line: who waits and who was called, in its order (preferential first)."""
    business = await _business(db, user)
    entries = await arrange(db, business)
    await db.commit()
    return [QueueEntryRead.model_validate(entry) for entry in entries]


async def _entry(db: AsyncSession, user: User, entry_id: int) -> QueueEntry:
    entry = await db.scalar(
        select(QueueEntry).where(
            QueueEntry.id == entry_id, QueueEntry.business_id == user.business_id
        )
    )
    if entry is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    return entry


@router.post("/api/queue/{entry_id}/{action}", responses=NOT_FOUND)
async def move_in_queue(
    entry_id: int, action: str, user: CurrentUser, db: DbSession
) -> QueueEntryRead:
    """`call` tells them it's their turn (a simulated message to their phone), `done` takes
    them off after they were attended and `left` when they went away; `up` and `down` move
    someone waiting one place."""
    entry = await _entry(db, user, entry_id)
    business = await _business(db, user)
    if action == "call":
        entry.status = QueueStatus.CALLED
        entry.called_at = now()
        await staff_message(
            db,
            business,
            "queue_called",
            entry.phone,
            f"Hola {entry.name.split()[0]}, ¡te toca en {business.name}! Te esperamos.",
        )
    elif action == "done":
        entry.status = QueueStatus.DONE
    elif action == "left":
        entry.status = QueueStatus.LEFT
    elif action in ("up", "down"):
        await move(db, business, entry, -1 if action == "up" else 1)
    else:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    await db.flush()
    await notify_next(db, business)
    await db.commit()
    return QueueEntryRead.model_validate(entry)


# Quotes


@router.get("/api/quotes")
async def list_quotes(user: CurrentUser, db: DbSession) -> list[PriceQuoteRead]:
    rows = await db.scalars(
        select(PriceQuote)
        .where(PriceQuote.business_id == user.business_id)
        .order_by(PriceQuote.id.desc())
        .limit(200)
    )
    return [PriceQuoteRead.model_validate(quote) for quote in rows]


@router.post("/api/quotes", status_code=status.HTTP_201_CREATED)
async def create_quote(body: PriceQuoteCreate, user: CurrentUser, db: DbSession) -> PriceQuoteRead:
    """A quote with its own code; its link shows it to the customer."""
    for _ in range(5):
        quote = PriceQuote(
            business_id=user.business_id,
            code="P" + "".join(secrets.choice(CODE_LETTERS) for _ in range(7)),
            customer_name=body.customer_name,
            phone=body.phone,
            items=[item.model_dump() for item in body.items],
            note=body.note,
            valid_until=body.valid_until,
        )
        db.add(quote)
        try:
            await db.commit()
        except IntegrityError:
            await db.rollback()
            continue
        return PriceQuoteRead.model_validate(quote)
    raise HTTPException(status.HTTP_503_SERVICE_UNAVAILABLE, "try_again")


@router.delete("/api/quotes/{quote_id}", status_code=status.HTTP_204_NO_CONTENT)
async def delete_quote(quote_id: int, user: CurrentUser, db: DbSession) -> None:
    quote = await db.scalar(
        select(PriceQuote).where(
            PriceQuote.id == quote_id, PriceQuote.business_id == user.business_id
        )
    )
    if quote is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "quote_not_found")
    await db.delete(quote)
    await db.commit()


# Messages to the team


@router.get("/api/staff-messages")
async def list_staff_messages(user: CurrentUser, db: DbSession) -> list[StaffMessageRead]:
    """The latest messages to the team and the business (simulated), newest first. Reading
    them writes the owner's daily and weekly summaries that are due."""
    await owner_summaries(db, await _business(db, user), now())
    await db.commit()
    rows = await db.scalars(
        select(StaffMessage)
        .where(StaffMessage.business_id == user.business_id)
        .order_by(StaffMessage.id.desc())
        .limit(200)
    )
    return [StaffMessageRead.model_validate(message) for message in rows]


@router.post("/api/team/tomorrow")
async def send_tomorrow(user: CurrentUser, db: DbSession) -> SentCount:
    """Each professional with a phone gets tomorrow's list of their bookings (simulated)."""
    business = await _business(db, user)
    tz = ZoneInfo(business.timezone)
    tomorrow = now().astimezone(tz).date() + timedelta(days=1)
    start, end = day_bounds(tomorrow, tz)
    rows = await db.execute(
        select(Booking.resource_id, Booking.starts_at, Service.name, Customer.full_name)
        .join(Service, Service.id == Booking.service_id)
        .join(Customer, Customer.id == Booking.customer_id)
        .where(
            Booking.business_id == business.id,
            Booking.starts_at >= start,
            Booking.starts_at < end,
            Booking.status.in_(ACTIVE_STATUSES),
        )
        .order_by(Booking.starts_at)
    )
    by_resource: dict[int, list[str]] = defaultdict(list)
    for resource_id, starts, service, customer in rows.all():
        by_resource[resource_id].append(
            f"{starts.astimezone(tz).strftime('%H:%M')} {service} ({customer})"
        )
    sent = 0
    for resource in await db.scalars(
        select(Resource).where(Resource.business_id == business.id, Resource.is_active)
    ):
        lines = by_resource.get(resource.id)
        if not lines or not resource.phone:
            continue
        text = f"Tu agenda de mañana en {business.name}:\n" + "\n".join(lines)
        if await staff_message(db, business, "tomorrow", resource.phone, text):
            sent += 1
    await db.commit()
    return SentCount(sent=sent)


@router.post("/api/bookings/ask-confirm")
async def ask_to_confirm(body: DayPick, user: CurrentUser, db: DbSession) -> SentCount:
    """A message (simulated) to everyone booked that day who hasn't confirmed they're coming,
    asking them to confirm with their link."""
    business = await _business(db, user)
    start, end = day_bounds(body.day, ZoneInfo(business.timezone))
    rows = await db.execute(
        select(Booking, Service.name)
        .join(Service, Service.id == Booking.service_id)
        .where(
            Booking.business_id == business.id,
            Booking.starts_at >= start,
            Booking.starts_at < end,
            Booking.status == BookingStatus.CONFIRMED,
            Booking.attendance_confirmed_at.is_(None),
        )
    )
    at = now()
    sent = 0
    for booking, service_name in rows.all():
        customer = await db.get_one(Customer, booking.customer_id)
        text = (
            f"Hola {called(customer)}, ¿venís a tu turno de {service_name} en {business.name} "
            f"el {when(business, booking.starts_at)}? Confirmalo, o cancelalo si no podés, con "
            f"el link de tu reserva."
        )
        await queue(db, business, customer, NotificationKind.CONFIRM_ASK, text, at, booking)
        sent += 1
    await db.commit()
    return SentCount(sent=sent)


@router.post("/api/bookings/{booking_id}/call", responses=NOT_FOUND)
async def call_in(booking_id: int, user: CurrentUser, db: DbSession) -> SentCount:
    """Tells a customer who's waiting that they're called in (simulated message)."""
    booking = await _booking(db, user, booking_id)
    business = await _business(db, user)
    customer = await db.get_one(Customer, booking.customer_id)
    await queue(
        db,
        business,
        customer,
        NotificationKind.CALLED,
        f"Hola {called(customer)}, ¡ya te atendemos! Pasá cuando quieras.",
        now(),
        booking,
    )
    await db.commit()
    return SentCount(sent=1)


def _first_visits(
    rows: list[tuple[Customer, datetime]], today: date, tz: ZoneInfo
) -> list[AnniversaryRead]:
    found: list[AnniversaryRead] = []
    for customer, first in rows:
        local = first.astimezone(tz).date()
        if local.year >= today.year:
            continue
        try:
            this_year = local.replace(year=today.year)
        except ValueError:
            this_year = local.replace(year=today.year, day=28)
        if 0 <= (this_year - today).days <= 6:
            found.append(
                AnniversaryRead(
                    customer_id=customer.id,
                    full_name=customer.full_name,
                    phone=customer.phone,
                    first_visit=local,
                    accepts_marketing=customer.accepts_marketing,
                )
            )
    return found


async def _anniversaries(db: AsyncSession, business: Business) -> list[AnniversaryRead]:
    tz = ZoneInfo(business.timezone)
    first = (
        select(Booking.customer_id, func.min(Booking.starts_at).label("first"))
        .where(Booking.business_id == business.id, Booking.status == BookingStatus.COMPLETED)
        .group_by(Booking.customer_id)
        .subquery()
    )
    rows = await db.execute(
        select(Customer, first.c.first)
        .join(first, first.c.customer_id == Customer.id)
        .where(Customer.archived.is_(False))
    )
    return _first_visits([(c, f) for c, f in rows.all()], now().astimezone(tz).date(), tz)


@router.get("/api/anniversaries")
async def anniversaries(user: CurrentUser, db: DbSession) -> list[AnniversaryRead]:
    """Customers whose first visit turns years in the next 7 days."""
    return await _anniversaries(db, await _business(db, user))


@router.post("/api/anniversaries/send")
async def send_anniversaries(user: OwnerUser, db: DbSession) -> SentCount:
    """A thanks (simulated) to those of them who accept promotions."""
    business = await _business(db, user)
    at = now()
    sent = 0
    for item in await _anniversaries(db, business):
        if not item.accepts_marketing:
            continue
        customer = await db.get_one(Customer, item.customer_id)
        years = at.year - item.first_visit.year
        text = (
            f"Hola {called(customer)}, ¡se cumple{'n' if years > 1 else ''} {years} "
            f"año{'s' if years > 1 else ''} de tu primera visita a {business.name}! Gracias "
            f"por elegirnos."
        )
        await queue(db, business, customer, NotificationKind.ANNIVERSARY, text, at)
        sent += 1
    await db.commit()
    return SentCount(sent=sent)


# Deleting customers' data


def _erase(customer: Customer) -> None:
    """What identifies them goes; their bookings stay, for the reports, without their name."""
    customer.full_name = "Cliente borrado"
    customer.phone = f"borrado-{customer.id}"
    customer.email = None
    for field in (
        "notes",
        "alert",
        "preferred_name",
        "insurance",
        "document",
        "emergency_contact",
        "address",
        "company",
        "public_note",
        "blocked_reason",
    ):
        setattr(customer, field, "")
    customer.tags = []
    customer.fields = {}
    customer.birth_month = None
    customer.birth_day = None
    customer.accepts_marketing = False
    customer.marketing_consent_at = None
    customer.archived = True
    customer.deletion_requested_at = None


@router.post("/api/customers/{customer_id}/erase", responses=NOT_FOUND)
async def erase_customer(customer_id: int, user: OwnerUser, db: DbSession) -> SentCount:
    """Delete a customer's data (they asked, or the business decided). 409 has_upcoming while
    they have a booking ahead: cancel it first."""
    customer = await db.scalar(
        select(Customer).where(Customer.id == customer_id, Customer.business_id == user.business_id)
    )
    if customer is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    upcoming = await db.scalar(
        select(Booking.id)
        .where(
            Booking.customer_id == customer.id,
            Booking.status.in_(ACTIVE_STATUSES),
            Booking.starts_at > now(),
        )
        .limit(1)
    )
    if upcoming is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "has_upcoming")
    _erase(customer)
    await db.execute(
        update(Notification)
        .where(Notification.customer_id == customer.id, Notification.send_at > now())
        .values(cancelled=True)
    )
    await db.commit()
    return SentCount(sent=1)


@router.post("/api/customers/erase-inactive")
async def erase_inactive(body: EraseInactive, user: OwnerUser, db: DbSession) -> SentCount:
    """Delete the data of customers with no booking in that many months and none ahead."""
    since = now() - timedelta(days=30 * body.months)
    recent = (
        select(Booking.customer_id)
        .where(Booking.business_id == user.business_id, Booking.starts_at >= since)
        .distinct()
    )
    customers = await db.scalars(
        select(Customer).where(
            Customer.business_id == user.business_id,
            Customer.id.not_in(recent),
            Customer.full_name != "Cliente borrado",
            Customer.created_at < since,
        )
    )
    erased = 0
    for customer in customers:
        _erase(customer)
        erased += 1
    await db.commit()
    return SentCount(sent=erased)


# Photos customers attach


@router.get("/api/bookings/{booking_id}/photos", responses=NOT_FOUND)
async def booking_photos(booking_id: int, user: CurrentUser, db: DbSession) -> list[PhotoRead]:
    booking = await _booking(db, user, booking_id)
    rows = await db.execute(
        select(
            BookingPhoto.id, BookingPhoto.kind, BookingPhoto.content_type, BookingPhoto.created_at
        )
        .where(BookingPhoto.booking_id == booking.id)
        .order_by(BookingPhoto.id)
    )
    return [
        PhotoRead(id=pid, kind=kind.value, content_type=ctype, created_at=at)
        for pid, kind, ctype, at in rows.all()
    ]


@router.get("/api/photos/{photo_id}", responses=NOT_FOUND)
async def photo(photo_id: int, user: CurrentUser, db: DbSession) -> Response:
    found = await db.scalar(
        select(BookingPhoto).where(
            BookingPhoto.id == photo_id, BookingPhoto.business_id == user.business_id
        )
    )
    if found is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "photo_not_found")
    return Response(
        found.data,
        media_type=found.content_type,
        headers={"Cache-Control": "private, max-age=3600", "X-Content-Type-Options": "nosniff"},
    )


# The visit's real time


@router.post("/api/bookings/{booking_id}/start", responses=NOT_FOUND)
async def start_visit(booking_id: int, user: CurrentUser, db: DbSession) -> BookingRead:
    """The visit started now; again on a started one takes the mark off."""
    booking = await _booking(db, user, booking_id)
    booking.started_at = None if booking.started_at else now()
    booking.finished_at = None
    await db.commit()
    return await _read(db, booking)


@router.post("/api/bookings/{booking_id}/finish", responses=NOT_FOUND)
async def finish_visit(booking_id: int, user: CurrentUser, db: DbSession) -> BookingRead:
    """The visit finished now; the reports compare it with the service's time."""
    booking = await _booking(db, user, booking_id)
    at = now()
    booking.started_at = booking.started_at or booking.starts_at
    booking.finished_at = at
    await db.commit()
    return await _read(db, booking)


async def _read(db: AsyncSession, booking: Booking) -> BookingRead:
    loaded = await db.scalar(
        select(Booking)
        .where(Booking.id == booking.id)
        .options(
            selectinload(Booking.service),
            selectinload(Booking.resource),
            selectinload(Booking.customer),
        )
        .execution_options(populate_existing=True)
    )
    return BookingRead.model_validate(loaded)


# The team's clock


@router.post("/api/team/clock")
async def clock(user: CurrentUser, db: DbSession) -> ClockEntryRead:
    """Start a shift, or end the one going on."""
    entry = await db.scalar(
        select(TimeClock).where(TimeClock.user_id == user.id, TimeClock.out_at.is_(None))
    )
    at = now()
    if entry is None:
        entry = TimeClock(business_id=user.business_id, user_id=user.id, in_at=at)
        db.add(entry)
    else:
        entry.out_at = at
    await db.commit()
    return ClockEntryRead.model_validate(entry)


@router.get("/api/team/clock")
async def clock_month(
    user: CurrentUser,
    db: DbSession,
    month: Annotated[str, Query(pattern=r"^\d{4}-\d{2}$")] | None = None,
) -> ClockMonthRead:
    """The month's shifts (this month without one) and the hours of each person; someone of
    the team sees only their own."""
    business = await _business(db, user)
    tz = ZoneInfo(business.timezone)
    today = now().astimezone(tz).date()
    year, number = (int(part) for part in (month or today.strftime("%Y-%m")).split("-"))
    first = date(year, number, 1)
    after = date(year + (number == 12), number % 12 + 1, 1)
    start, _ = day_bounds(first, tz)
    end, _ = day_bounds(after, tz)
    query = select(TimeClock).where(
        TimeClock.business_id == business.id, TimeClock.in_at >= start, TimeClock.in_at < end
    )
    if user.role != Role.OWNER:
        query = query.where(TimeClock.user_id == user.id)
    entries = list(await db.scalars(query.order_by(TimeClock.in_at)))
    at = now()
    minutes: dict[int, float] = defaultdict(float)
    working: set[int] = set()
    for entry in entries:
        minutes[entry.user_id] += ((entry.out_at or at) - entry.in_at).total_seconds() / 60
        if entry.out_at is None:
            working.add(entry.user_id)
    people_query = select(User).where(User.business_id == business.id, User.is_active)
    if user.role != Role.OWNER:
        people_query = people_query.where(User.id == user.id)
    people = [
        ClockPersonRead(
            user_id=person.id,
            full_name=person.full_name,
            minutes=round(minutes.get(person.id, 0)),
            working=person.id in working,
        )
        for person in await db.scalars(people_query.order_by(User.full_name))
    ]
    return ClockMonthRead(
        people=people, entries=[ClockEntryRead.model_validate(entry) for entry in entries]
    )


# Payments


@router.patch("/api/cash/payments/{payment_id}", responses=NOT_FOUND)
async def reassign_payment(
    payment_id: int, body: PaymentReassign, user: OwnerUser, db: DbSession
) -> SentCount:
    """Move what was taken at the counter (and its tip) to another professional."""
    payment = await db.scalar(
        select(CounterPayment).where(
            CounterPayment.id == payment_id, CounterPayment.business_id == user.business_id
        )
    )
    if payment is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "payment_not_found")
    owned = await db.scalar(
        select(Resource.id).where(
            Resource.id == body.resource_id, Resource.business_id == user.business_id
        )
    )
    if owned is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
    payment.resource_id = body.resource_id
    await db.commit()
    return SentCount(sent=1)


# Services from a CSV


class ServicesCsv(BaseModel):
    """A CSV with a header: nombre (or name), duracion (minutes), precio, and optionally
    categoria and descripcion."""

    csv: Annotated[str, Field(max_length=500_000)]


HEADERS = {
    "nombre": "name",
    "name": "name",
    "servicio": "name",
    "duracion": "duration",
    "duración": "duration",
    "duration": "duration",
    "minutos": "duration",
    "precio": "price",
    "price": "price",
    "categoria": "category",
    "categoría": "category",
    "category": "category",
    "descripcion": "description",
    "descripción": "description",
    "description": "description",
}


def _money(text: str) -> int | None:
    """ "$12.500", "12500" or "12500,50" in minor units."""
    cleaned = text.strip().replace("$", "").replace(" ", "")
    if not cleaned:
        return None
    if "," in cleaned:
        whole, _, cents = cleaned.rpartition(",")
        whole = whole.replace(".", "")
    else:
        whole, cents = cleaned.replace(".", ""), "0"
    if not whole.isdigit() or not cents.isdigit():
        return None
    return int(whole) * 100 + int(cents[:2].ljust(2, "0"))


@router.post("/api/services/import", responses={403: {"model": ErrorRead}})
async def import_services(body: ServicesCsv, user: OwnerUser, db: DbSession) -> ServicesImported:
    """New services from a CSV (up to 200 rows), off for online booking until they get who
    gives them; a name already there is skipped, like a row without name, minutes or price."""
    text = body.csv.lstrip("\ufeff")
    first = text.splitlines()[0] if text else ""
    try:
        dialect: type[csv.Dialect] | csv.Dialect = csv.Sniffer().sniff(first, delimiters=",;\t")
    except csv.Error:
        dialect = csv.excel
    reader = csv.reader(io.StringIO(text), dialect)
    header = [HEADERS.get(name.strip().lower(), "") for name in next(reader, [])]
    existing = {
        name.lower()
        for name in await db.scalars(
            select(Service.name).where(Service.business_id == user.business_id)
        )
    }
    created = skipped = 0
    for index, values in enumerate(reader):
        if index >= 200:
            break
        row = {key: value.strip() for key, value in zip(header, values, strict=False) if key}
        name = row.get("name", "")[:80]
        duration = row.get("duration", "")
        price = _money(row.get("price", ""))
        if not name or not duration.isdigit() or price is None or name.lower() in existing:
            skipped += 1
            continue
        minutes = int(duration)
        if not 5 <= minutes <= 24 * 60:
            skipped += 1
            continue
        db.add(
            Service(
                business_id=user.business_id,
                name=name,
                duration_minutes=minutes,
                price_minor=price,
                category=row.get("category", "")[:60],
                description=row.get("description", "")[:500],
                resources=[],
            )
        )
        existing.add(name.lower())
        created += 1
    await db.commit()
    return ServicesImported(created=created, skipped=skipped)
