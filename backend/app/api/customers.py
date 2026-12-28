"""The business's customers: who they are, what they booked and the business's notes on them."""

import re
import unicodedata
from collections import Counter
from datetime import timedelta
from typing import Annotated, Any, Literal
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, Response, status
from pydantic import TypeAdapter, ValidationError
from sqlalchemy import Select, and_, case, func, or_, select, update
from sqlalchemy.orm import aliased, selectinload

from app.auth import AppSettings, CurrentUser, DbSession, OwnerUser
from app.bookings import now
from app.csvfile import csv_response, read_rows
from app.loyalty import card
from app.models import (
    ACTIVE_STATUSES,
    Booking,
    BookingStatus,
    Business,
    CancelledBy,
    Customer,
    CustomerPackage,
    Notification,
    Resource,
    Review,
    WaitlistEntry,
)
from app.notify import booking_changed, next_birthday, schedule_birthday
from app.schemas import (
    BirthdayRead,
    BookingRead,
    BulkTag,
    CancelledCount,
    CancelUpcoming,
    CreditChange,
    CustomerDetail,
    CustomerImport,
    CustomerImportRead,
    CustomerMerge,
    CustomerRead,
    CustomerUpdate,
    DuplicatePair,
    Email,
    ErrorRead,
    ImportSkip,
    Name,
    Phone,
    ReasonCount,
    Tag,
    TagRename,
    TagRenamed,
)

router = APIRouter(prefix="/api/customers", tags=["customers"])


def _stats() -> Select[Customer, int, int, int, int, Any, Any, Any, Any, Any, Any]:
    completed = Booking.status == BookingStatus.COMPLETED
    friend = aliased(Customer)
    referrer = aliased(Customer)
    referrals = (
        select(func.count(friend.id))
        .where(friend.referred_by_id == Customer.id)
        .correlate(Customer)
        .scalar_subquery()
    )
    referred_by = (
        select(referrer.full_name)
        .where(referrer.id == Customer.referred_by_id)
        .correlate(Customer)
        .scalar_subquery()
    )
    return (
        select(
            Customer,
            func.count(Booking.id),
            func.count(case((completed, 1))),
            func.count(case((Booking.status == BookingStatus.NO_SHOW, 1))),
            func.count(case((Booking.status == BookingStatus.CANCELLED, 1))),
            func.coalesce(func.sum(case((completed, Booking.price_minor))), 0),
            func.max(case((completed, Booking.starts_at))),
            func.min(case((completed, Booking.starts_at))),
            referrals,
            referred_by,
            func.min(
                case(
                    (
                        and_(Booking.status.in_(ACTIVE_STATUSES), Booking.starts_at > func.now()),
                        Booking.starts_at,
                    )
                )
            ),
        )
        .outerjoin(Booking, Booking.customer_id == Customer.id)
        .group_by(Customer.id)
    )


def inactive_since(cutoff: Any) -> Any:
    """For `_stats`: customers who came at least once, last before `cutoff`, with nothing booked
    from now on."""
    upcoming = and_(Booking.status.in_(ACTIVE_STATUSES), Booking.starts_at > now())
    return and_(
        func.max(case((Booking.status == BookingStatus.COMPLETED, Booking.starts_at))) < cutoff,
        func.count(case((upcoming, 1))) == 0,
    )


def _read(row: Any, business: Business) -> CustomerRead:
    (
        customer,
        bookings,
        completed,
        no_shows,
        cancelled,
        spent,
        last_visit,
        first_visit,
        referrals,
        referred_by,
        next_booking,
    ) = row
    stamps, ready = card(business, completed, customer.rewards_used)
    return CustomerRead(
        accepts_marketing=customer.accepts_marketing,
        no_messages=customer.no_messages,
        first_visit=first_visit,
        insurance=customer.insurance,
        document=customer.document,
        emergency_contact=customer.emergency_contact,
        address=customer.address,
        company=customer.company,
        archived=customer.archived,
        public_note=customer.public_note,
        referral_code=customer.referral_code,
        referrals=referrals or 0,
        referred_by_name=referred_by or "",
        preferred_resource_id=customer.preferred_resource_id,
        credit_minor=customer.credit_minor,
        blocked_reason=customer.blocked_reason,
        preferred_name=customer.preferred_name,
        contact_preference=customer.contact_preference,
        next_booking_at=next_booking,
        loyalty_stamps=stamps,
        reward_ready=ready,
        id=customer.id,
        full_name=customer.full_name,
        phone=customer.phone,
        email=customer.email,
        notes=customer.notes,
        alert=customer.alert,
        tags=list(customer.tags),
        blocked=customer.blocked,
        trusted=customer.trusted,
        bookings=bookings,
        completed=completed,
        no_shows=no_shows,
        cancelled=cancelled,
        spent_minor=int(spent),
        last_visit=last_visit,
        birthday=birthday_text(customer),
        fields=dict(customer.fields),
        deletion_requested_at=customer.deletion_requested_at,
    )


def birthday_text(customer: Customer) -> str | None:
    if customer.birth_month is None or customer.birth_day is None:
        return None
    return f"{customer.birth_month:02d}-{customer.birth_day:02d}"


@router.get("")
async def list_customers(
    user: CurrentUser,
    db: DbSession,
    search: str | None = None,
    tag: str | None = None,
    inactive_days: Annotated[int | None, Query(ge=1, le=3650)] = None,
    archived: bool = False,
    sort: Literal[
        "name", "last_visit", "spent", "visits", "newest", "no_shows", "cancellations"
    ] = "name",
) -> list[CustomerRead]:
    """The business's customers, by name or `sort` (last visit, what they spent or visits, most
    first, or the newest record); `search` matches name, phone or email, `tag` one tag, and
    `inactive_days` keeps those whose last visit was at least that long ago and have nothing
    booked."""
    business = await db.get_one(Business, user.business_id)
    completed = Booking.status == BookingStatus.COMPLETED
    orders: dict[str, list[Any]] = {
        "name": [Customer.full_name],
        "last_visit": [
            func.max(case((completed, Booking.starts_at))).desc().nulls_last(),
            Customer.full_name,
        ],
        "spent": [
            func.coalesce(func.sum(case((completed, Booking.price_minor))), 0).desc(),
            Customer.full_name,
        ],
        "visits": [func.count(case((completed, 1))).desc(), Customer.full_name],
        "newest": [Customer.created_at.desc(), Customer.id.desc()],
        "cancellations": [
            func.count(case((Booking.status == BookingStatus.CANCELLED, 1))).desc(),
            Customer.full_name,
        ],
        "no_shows": [
            func.count(case((Booking.status == BookingStatus.NO_SHOW, 1))).desc(),
            Customer.full_name,
        ],
    }
    order = orders[sort]
    query = (
        _stats()
        .where(Customer.business_id == user.business_id, Customer.archived.is_(archived))
        .order_by(*order)
    )
    if inactive_days is not None:
        query = query.having(inactive_since(now() - timedelta(days=inactive_days)))
    if search:
        pattern = f"%{search.strip()}%"
        query = query.where(
            or_(
                Customer.full_name.ilike(pattern),
                Customer.phone.ilike(pattern),
                Customer.email.ilike(pattern),
                Customer.document.ilike(pattern),
                Customer.notes.ilike(pattern),
            )
        )
    if tag:
        query = query.where(Customer.tags.contains([tag]))
    return [_read(row, business) for row in (await db.execute(query.limit(500))).all()]


@router.get("/export.vcf", responses={403: {"model": ErrorRead}})
async def export_contacts(user: OwnerUser, db: DbSession) -> Response:
    """All the customers as contacts (vCard 3.0) to add to a phone, with name, phone and
    email."""

    def escape(text: str) -> str:
        return (
            text.replace("\\", "\\\\")
            .replace(",", "\\,")
            .replace(";", "\\;")
            .replace("\n", " ")
            .replace("\r", " ")
        )

    cards = []
    for customer in await db.scalars(
        select(Customer)
        .where(Customer.business_id == user.business_id)
        .order_by(Customer.full_name)
    ):
        lines = ["BEGIN:VCARD", "VERSION:3.0", f"FN:{escape(customer.full_name)}"]
        lines.append(f"N:{escape(customer.full_name)};;;;")
        lines.append(f"TEL;TYPE=CELL:{escape(customer.phone)}")
        if customer.email:
            lines.append(f"EMAIL:{escape(customer.email)}")
        lines.append("END:VCARD")
        cards.append("\r\n".join(lines))
    return Response(
        content="\r\n".join(cards) + ("\r\n" if cards else ""),
        media_type="text/vcard; charset=utf-8",
        headers={"Content-Disposition": 'attachment; filename="clientes.vcf"'},
    )


@router.get("/export.csv", responses={403: {"model": ErrorRead}})
async def export_customers(user: OwnerUser, db: DbSession, tag: str | None = None) -> Response:
    """All the customers as a CSV (or those with `tag`), with their visits, spending and whether
    they accept promotions. The same columns can be imported back."""
    query = _stats().where(Customer.business_id == user.business_id).order_by(Customer.full_name)
    if tag:
        query = query.where(Customer.tags.contains([tag]))
    rows = []
    for customer, bookings, completed, no_shows, cancelled, spent, last_visit, *_ in (
        await db.execute(query)
    ).all():
        rows.append(
            (
                customer.full_name,
                customer.phone,
                customer.email or "",
                "; ".join(customer.tags),
                customer.notes,
                bookings,
                completed,
                no_shows,
                cancelled,
                f"{int(spent) / 100:.2f}",
                last_visit.date().isoformat() if last_visit else "",
                "si" if customer.accepts_marketing else "no",
                customer.document,
                customer.insurance,
                customer.company,
                customer.address,
            )
        )
    header = (
        "nombre",
        "telefono",
        "email",
        "etiquetas",
        "notas",
        "turnos",
        "atendidos",
        "ausentes",
        "cancelados",
        "gastado",
        "ultima_visita",
        "acepta_promociones",
        "dni",
        "obra_social",
        "empresa",
        "direccion",
    )
    return csv_response("clientes.csv", header, rows)


_name = TypeAdapter(Name)
_phone = TypeAdapter(Phone)
_email = TypeAdapter(Email)
_tag = TypeAdapter(Tag)


@router.post("/tags/add", responses={403: {"model": ErrorRead}})
async def add_tag(body: BulkTag, user: OwnerUser, db: DbSession) -> TagRenamed:
    """Put one tag on many customers at once (those a search showed); how many got it new."""
    tagged = 0
    for customer in await db.scalars(
        select(Customer).where(
            Customer.business_id == user.business_id, Customer.id.in_(body.customer_ids)
        )
    ):
        if body.tag not in customer.tags and len(customer.tags) < 10:
            customer.tags = [*customer.tags, body.tag]
            tagged += 1
    await db.commit()
    return TagRenamed(customers=tagged)


@router.post(
    "/{customer_id}/credit", responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}}
)
async def change_credit(
    customer_id: int, body: CreditChange, user: OwnerUser, db: DbSession
) -> CustomerDetail:
    """Add money to a customer's credit (a refund kept, a courtesy) or take some off; it never
    goes below zero. Online, the credit pays deposits first. The reason goes in their notes."""
    customer = await db.scalar(
        select(Customer).where(Customer.id == customer_id, Customer.business_id == user.business_id)
    )
    if customer is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    customer.credit_minor = max(0, customer.credit_minor + body.amount_minor)
    if body.reason:
        line = f"Saldo a favor ({body.amount_minor / 100:+.2f}): {body.reason}"
        customer.notes = f"{customer.notes}\n{line}".strip()[:1000]
    business_id = user.business_id
    await db.commit()
    db.expire_all()
    return await _detail(db, business_id, customer_id)


@router.post(
    "/{customer_id}/cancel-upcoming",
    responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}},
)
async def cancel_upcoming(
    customer_id: int, body: CancelUpcoming, user: OwnerUser, db: DbSession, settings: AppSettings
) -> CancelledCount:
    """Cancel all of a customer's coming bookings at once (they moved, they stopped coming),
    each with its message (simulated) and a paid deposit marked to give back."""
    customer = await db.scalar(
        select(Customer).where(Customer.id == customer_id, Customer.business_id == user.business_id)
    )
    if customer is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    at = now()
    upcoming = list(
        await db.scalars(
            select(Booking).where(
                Booking.customer_id == customer.id,
                Booking.status.in_(ACTIVE_STATUSES),
                Booking.starts_at > at,
            )
        )
    )
    for booking in upcoming:
        before = booking.status
        booking.status = BookingStatus.CANCELLED
        booking.cancelled_by = CancelledBy.BUSINESS
        booking.cancel_reason = body.reason
        booking.hold_expires_at = None
        booking.refund_due = booking.deposit_paid
        await booking_changed(db, settings, booking, before, at)
    await db.commit()
    return CancelledCount(cancelled=len(upcoming))


@router.post("/import", responses={403: {"model": ErrorRead}, 422: {"model": ErrorRead}})
async def import_customers(
    body: CustomerImport, user: OwnerUser, db: DbSession
) -> CustomerImportRead:
    """Bring customers in from a CSV (up to 5000 rows; tags separated by commas or semicolons).
    A phone already there updates that customer: name, and email, tags and notes when the file
    has them. Rows that can't be read are skipped and listed. 422 missing_columns without name
    and phone columns."""
    rows, fields = read_rows(body.csv, limit=5000)
    if not {"full_name", "phone"} <= fields:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "missing_columns")
    created = updated = 0
    skipped: list[ImportSkip] = []
    seen: set[str] = set()
    for line, row in rows:
        try:
            name = _name.validate_python(row.get("full_name", ""))
            phone = _phone.validate_python(row.get("phone", ""))
            email = _email.validate_python(row["email"]) if row.get("email") else None
            tags = [
                _tag.validate_python(t)
                for t in re.split(r"[;,|]", row.get("tags", ""))
                if t.strip()
            ]
        except ValidationError as error:
            field = str(error.errors()[0]["loc"][0]) if error.errors()[0]["loc"] else ""
            skipped.append(ImportSkip(line=line, reason=f"invalid {field or 'value'}".strip()))
            continue
        if phone in seen:
            skipped.append(ImportSkip(line=line, reason="repeated phone"))
            continue
        seen.add(phone)
        customer = await db.scalar(
            select(Customer).where(
                Customer.business_id == user.business_id, Customer.phone == phone
            )
        )
        if customer is None:
            customer = Customer(business_id=user.business_id, phone=phone, full_name=name)
            db.add(customer)
            created += 1
        else:
            updated += 1
        customer.full_name = name
        if email:
            customer.email = email
        if tags:
            customer.tags = list(dict.fromkeys([*(customer.tags or []), *tags]))[:10]
        if row.get("notes"):
            customer.notes = row["notes"][:1000]
    await db.commit()
    return CustomerImportRead(created=created, updated=updated, skipped=skipped[:200])


async def _detail(db: DbSession, business_id: int, customer_id: int) -> CustomerDetail:
    row = (
        await db.execute(
            _stats().where(Customer.id == customer_id, Customer.business_id == business_id)
        )
    ).one_or_none()
    if row is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    business = await db.get_one(Business, business_id)
    history = await db.scalars(
        select(Booking)
        .where(Booking.customer_id == customer_id, Booking.business_id == business_id)
        .options(
            selectinload(Booking.service),
            selectinload(Booking.resource),
            selectinload(Booking.customer),
        )
        .order_by(Booking.starts_at.desc())
        .limit(100)
    )
    bookings = list(history)
    came = Counter(b.service.name for b in bookings if b.status == BookingStatus.COMPLETED)
    read = _read(row, business)
    read.favorite_service_name = came.most_common(1)[0][0] if came else ""
    last = next((b for b in bookings if b.status == BookingStatus.COMPLETED), None)
    if last is not None:
        read.last_resource_name = last.resource.name
        if last.service.rebook_days > 0:
            read.due_back_on = last.starts_at.astimezone(
                ZoneInfo(business.timezone)
            ).date() + timedelta(days=last.service.rebook_days)
    tz = ZoneInfo(business.timezone)
    slots = Counter(
        (b.starts_at.astimezone(tz).weekday(), b.starts_at.astimezone(tz).hour)
        for b in bookings
        if b.status == BookingStatus.COMPLETED
    )
    usual = slots.most_common(1)[0] if slots else None
    return CustomerDetail(
        **read.model_dump(),
        history=[BookingRead.model_validate(b) for b in bookings],
        usual_weekday=usual[0][0] if usual and usual[1] >= 3 else None,
        usual_hour=usual[0][1] if usual and usual[1] >= 3 else None,
    )


@router.get("/tags")
async def customer_tags(user: CurrentUser, db: DbSession) -> list[ReasonCount]:
    """The tags the business uses on its customers, most used first, with how many have each."""
    counts: Counter[str] = Counter()
    for tags in await db.scalars(
        select(Customer.tags).where(Customer.business_id == user.business_id)
    ):
        counts.update(tags)
    return [ReasonCount(reason=tag, count=count) for tag, count in counts.most_common(50)]


@router.get("/birthdays")
async def upcoming_birthdays(
    user: CurrentUser, db: DbSession, days: Annotated[int, Query(ge=0, le=60)] = 7
) -> list[BirthdayRead]:
    """Customers whose birthday comes in the next `days` days, today included, soonest first."""
    business = await db.get_one(Business, user.business_id)
    today = now().astimezone(ZoneInfo(business.timezone)).date()
    customers = await db.scalars(
        select(Customer).where(
            Customer.business_id == business.id, Customer.birth_month.is_not(None)
        )
    )
    found = []
    for customer in customers:
        text = birthday_text(customer)
        if text is None or customer.birth_month is None or customer.birth_day is None:
            continue
        until = (next_birthday(customer.birth_month, customer.birth_day, today) - today).days
        if until <= days:
            found.append(
                BirthdayRead(
                    customer_id=customer.id,
                    full_name=customer.full_name,
                    birthday=text,
                    days_until=until,
                )
            )
    return sorted(found, key=lambda item: (item.days_until, item.full_name))


def _plain_name(name: str) -> str:
    folded = unicodedata.normalize("NFKD", name.casefold())
    return " ".join("".join(c for c in folded if not unicodedata.combining(c)).split())


@router.post("/tags/rename", responses={403: {"model": ErrorRead}})
async def rename_tag(body: TagRename, user: OwnerUser, db: DbSession) -> TagRenamed:
    """Rename a tag on every customer who has it, or take it off them all with an empty `to`.
    A customer who already had the new tag keeps it once."""
    customers = list(
        await db.scalars(
            select(Customer).where(
                Customer.business_id == user.business_id, Customer.tags.contains([body.tag])
            )
        )
    )
    for customer in customers:
        tags = [body.to if tag == body.tag else tag for tag in customer.tags]
        customer.tags = [tag for tag in dict.fromkeys(tags) if tag]
    await db.commit()
    return TagRenamed(customers=len(customers))


@router.get("/duplicates")
async def duplicate_customers(user: CurrentUser, db: DbSession) -> list[DuplicatePair]:
    """Customers who look like the same person: the same phone written another way (its last 8
    digits match) or the same name. The one with more bookings comes first, to keep. At most
    50 pairs."""
    rows = (
        await db.execute(
            select(Customer.id, Customer.full_name, Customer.phone, func.count(Booking.id))
            .outerjoin(Booking, Booking.customer_id == Customer.id)
            .where(Customer.business_id == user.business_id)
            .group_by(Customer.id)
            .order_by(Customer.id)
        )
    ).all()
    pairs: list[DuplicatePair] = []
    seen: set[tuple[int, int]] = set()
    for reason in ("phone", "name"):
        groups: dict[str, list[Any]] = {}
        for row in rows:
            value = re.sub(r"\D", "", row[2])[-8:] if reason == "phone" else _plain_name(row[1])
            if len(value) >= (8 if reason == "phone" else 3):
                groups.setdefault(value, []).append(row)
        for group in groups.values():
            if len(group) < 2:
                continue
            group.sort(key=lambda row: (-row[3], row[0]))
            keep = group[0]
            for other in group[1:]:
                pair = (keep[0], other[0])
                if pair in seen:
                    continue
                seen.add(pair)
                pairs.append(
                    DuplicatePair(
                        keep_id=keep[0],
                        keep_name=keep[1],
                        other_id=other[0],
                        other_name=other[1],
                        reason=reason,
                    )
                )
    return pairs[:50]


@router.post(
    "/{customer_id}/merge",
    responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}, 422: {"model": ErrorRead}},
)
async def merge_customer(
    customer_id: int, body: CustomerMerge, user: OwnerUser, db: DbSession
) -> CustomerDetail:
    """Join two records of the same person: this customer's bookings, messages, waitlist
    entries, reviews and packages go to `into_id`, their notes and tags are added, and this
    record goes away."""
    if customer_id == body.into_id:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "same_customer")
    business_id = user.business_id
    found = {
        customer.id: customer
        for customer in await db.scalars(
            select(Customer)
            .where(
                Customer.business_id == business_id,
                Customer.id.in_([customer_id, body.into_id]),
            )
            .with_for_update()
        )
    }
    if len(found) != 2:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    gone, kept = found[customer_id], found[body.into_id]
    for model in (Booking, Notification, WaitlistEntry, Review, CustomerPackage):
        await db.execute(
            update(model).where(model.customer_id == gone.id).values(customer_id=kept.id)
        )
    kept.tags = list(dict.fromkeys([*kept.tags, *gone.tags]))[:10]
    if gone.notes and gone.notes not in kept.notes:
        kept.notes = "\n".join(part for part in (kept.notes, gone.notes) if part)[:1000]
    kept.alert = kept.alert or gone.alert
    kept.email = kept.email or gone.email
    if kept.birth_month is None and gone.birth_month is not None:
        kept.birth_month, kept.birth_day = gone.birth_month, gone.birth_day
    kept.blocked = kept.blocked or gone.blocked
    kept.trusted = kept.trusted or gone.trusted
    if gone.accepts_marketing and not kept.accepts_marketing:
        kept.accepts_marketing = True
        kept.marketing_consent_at = gone.marketing_consent_at
    kept.rewards_used += gone.rewards_used
    await db.flush()
    await db.delete(gone)
    await db.commit()
    kept_id = kept.id
    db.expire_all()
    return await _detail(db, business_id, kept_id)


@router.get("/{customer_id}", responses={404: {"model": ErrorRead}})
async def get_customer(customer_id: int, user: CurrentUser, db: DbSession) -> CustomerDetail:
    """A customer with their last 100 bookings, newest first."""
    return await _detail(db, user.business_id, customer_id)


@router.patch("/{customer_id}", responses={404: {"model": ErrorRead}})
async def update_customer(
    customer_id: int, body: CustomerUpdate, user: CurrentUser, db: DbSession
) -> CustomerDetail:
    """Notes, tags, and whether they're blocked from booking online or trusted to book without a
    deposit."""
    business_id = user.business_id
    customer = await db.scalar(
        select(Customer).where(Customer.id == customer_id, Customer.business_id == business_id)
    )
    if customer is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    changes = body.model_dump(exclude_unset=True, exclude_none=True)
    if (
        "accepts_marketing" in changes
        and changes["accepts_marketing"] != customer.accepts_marketing
    ):
        customer.marketing_consent_at = now() if changes["accepts_marketing"] else None
    preferred = changes.pop("preferred_resource_id", None)
    if preferred is not None:
        if preferred and not await db.scalar(
            select(Resource.id).where(Resource.id == preferred, Resource.business_id == business_id)
        ):
            raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
        customer.preferred_resource_id = preferred or None
    birthday = changes.pop("birthday", None)
    if "fields" in changes:
        changes["fields"] = {key: value for key, value in changes["fields"].items() if value}
    if birthday is not None:
        month, day = (int(part) for part in birthday.split("-")) if birthday else (None, None)
        customer.birth_month, customer.birth_day = month, day
    for field, value in changes.items():
        # The same tag twice counts once, in the order given.
        setattr(customer, field, list(dict.fromkeys(value)) if field == "tags" else value)
    if birthday is not None or "accepts_marketing" in changes:
        business = await db.get_one(Business, business_id)
        await schedule_birthday(db, business, customer, now())
    await db.commit()
    db.expire_all()
    return await _detail(db, business_id, customer_id)


@router.post(
    "/{customer_id}/reward",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead, "description": "no_reward"}},
)
async def give_reward(customer_id: int, user: CurrentUser, db: DbSession) -> CustomerDetail:
    """Mark the loyalty reward given: a new card starts. 409 no_reward when none waits."""
    business_id = user.business_id
    detail = await _detail(db, business_id, customer_id)
    if not detail.reward_ready:
        raise HTTPException(status.HTTP_409_CONFLICT, "no_reward")
    customer = await db.get_one(Customer, customer_id)
    customer.rewards_used += 1
    await db.commit()
    db.expire_all()
    return await _detail(db, business_id, customer_id)
