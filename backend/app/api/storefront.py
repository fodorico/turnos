"""The booking page's newer corners: buying gift cards and packages (simulated payment), the
walk-in line, asking for a time without choosing it, quotes, group class times, matches looking
for people, and what the customer does from their booking's link (photos, tips, an earlier time,
deleting their data)."""

import base64
import binascii
import secrets
import time
from datetime import date, datetime, timedelta
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, Request, status
from sqlalchemy import func, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.api.sales import CODE_LETTERS
from app.auth import AppSettings, DbSession
from app.bookings import (
    active_resource_ids,
    class_slots,
    customer_for,
    expire_holds,
    now,
    public_view,
    window,
)
from app.club import amount
from app.config import Settings
from app.limits import RateLimiter
from app.models import (
    ACTIVE_STATUSES,
    Booking,
    BookingPhoto,
    BookingStatus,
    Business,
    Customer,
    CustomerPackage,
    GiftCard,
    NotificationKind,
    Package,
    PageView,
    PhotoKind,
    PriceQuote,
    QueueEntry,
    QueueStatus,
    Resource,
    Service,
    WaitlistEntry,
)
from app.notify import page_url, queue
from app.pricing import base_price
from app.sales import normalize_code
from app.schemas import (
    ClassTimeRead,
    CustomerIn,
    ErrorRead,
    ExploreRead,
    GiftCardBought,
    GiftCardBuy,
    OpenSpotRead,
    OpenSpotsChange,
    PackageBought,
    PackageBuy,
    PhotoUpload,
    PublicBookingRead,
    PublicQuoteRead,
    QueueJoin,
    QueueJoined,
    QueuePlace,
    QuoteItem,
    TimeRequestCreate,
    TipCreate,
    WaitlistJoined,
)
from app.security import hash_token
from app.walkins import new_entry, wait_minutes, waiting_ahead

router = APIRouter(prefix="/api/public", tags=["public"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}
# Pictures are kept small: at most 2 MB each, and a few per booking.
MAX_PHOTO_BYTES = 2 * 1024 * 1024
MAX_PHOTOS = 3
# The first bytes of each kind of picture we take.
SIGNATURES = {
    "image/jpeg": (b"\xff\xd8\xff",),
    "image/png": (b"\x89PNG\r\n\x1a\n",),
    "image/webp": (b"RIFF",),
}


def _guard(request: Request, settings: Settings, website: str) -> None:
    """The same guard as booking: the hidden field stays empty and one address can't flood."""
    if website:
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "spam_suspected")
    limiter: RateLimiter = request.app.state.booking_limiter
    address = request.client.host if request.client else "unknown"
    span = settings.public_bookings_window_minutes * 60
    if not limiter.allow(address, settings.public_bookings_per_window, span, time.monotonic()):
        raise HTTPException(status.HTTP_429_TOO_MANY_REQUESTS, "too_many_requests")


async def _business(db: AsyncSession, slug: str) -> Business:
    business = await db.scalar(select(Business).where(Business.slug == slug))
    if business is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "business_not_found")
    return business


async def _booking(db: AsyncSession, token: str) -> Booking:
    booking = await db.scalar(
        select(Booking).where(Booking.manage_token_hash == hash_token(token)).with_for_update()
    )
    if booking is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "booking_not_found")
    return booking


def _today(business: Business, at: datetime) -> date:
    return at.astimezone(ZoneInfo(business.timezone)).date()


@router.post("/businesses/{slug}/view", status_code=status.HTTP_204_NO_CONTENT)
async def count_view(slug: str, db: DbSession) -> None:
    """The booking page opened once; the reports compare views with bookings."""
    business = await _business(db, slug)
    day = _today(business, now())
    row = await db.get(PageView, (business.id, day))
    if row is None:
        db.add(PageView(business_id=business.id, day=day, views=1))
    else:
        row.views += 1
    try:
        await db.commit()
    except IntegrityError:
        # Two views at once on a new day: the other one counted it.
        await db.rollback()


@router.get("/explore")
async def explore(
    db: DbSession,
    q: Annotated[str, Query(max_length=60)] = "",
    kind: Annotated[str, Query(max_length=60)] = "",
    city: Annotated[str, Query(max_length=80)] = "",
) -> list[ExploreRead]:
    """Businesses that chose to be listed, by name, kind or city, with online bookings open."""
    query = select(Business).where(Business.listed, Business.online_paused.is_(False))
    if q:
        like = f"%{q.strip()}%"
        query = query.where(Business.name.ilike(like) | Business.description.ilike(like))
    if kind:
        query = query.where(Business.kind.ilike(f"%{kind.strip()}%"))
    if city:
        query = query.where(Business.city.ilike(f"%{city.strip()}%"))
    rows = await db.scalars(query.order_by(Business.name).limit(60))
    return [
        ExploreRead(
            name=b.name,
            slug=b.slug,
            kind=b.kind,
            city=b.city,
            description=b.description[:200],
            cover_url=b.cover_url,
            brand_color=b.brand_color,
        )
        for b in rows
    ]


async def _new_card(db: AsyncSession, business: Business, body: GiftCardBuy) -> GiftCard:
    for _ in range(5):
        code = "-".join("".join(secrets.choice(CODE_LETTERS) for _ in range(4)) for _ in range(3))
        card = GiftCard(
            business_id=business.id,
            code=normalize_code(code),
            amount_minor=body.amount_minor,
            balance_minor=body.amount_minor,
            recipient=body.recipient or body.buyer.full_name,
            message=body.message,
            expires_at=now() + timedelta(days=365),
            online=True,
        )
        db.add(card)
        try:
            await db.flush()
        except IntegrityError:
            await db.rollback()
            continue
        return card
    raise HTTPException(status.HTTP_503_SERVICE_UNAVAILABLE, "try_again")


@router.post(
    "/businesses/{slug}/gift-cards",
    status_code=status.HTTP_201_CREATED,
    responses={404: {"model": ErrorRead}, 422: {"model": ErrorRead}},
)
async def buy_gift_card(
    slug: str, body: GiftCardBuy, db: DbSession, settings: AppSettings, request: Request
) -> GiftCardBought:
    """Buy a gift card of one of the amounts the business sells (the payment is simulated, like
    the deposit): it lasts a year and its code pays deposits or the visit. 422 invalid_amount
    for an amount it doesn't sell."""
    _guard(request, settings, "")
    business = await _business(db, slug)
    if body.amount_minor not in business.gift_card_amounts:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_amount")
    buyer = await customer_for(db, business, body.buyer)
    card = await _new_card(db, business, body)
    if body.recipient_phone:
        # A present: the code reaches them when the buyer chose (simulated), or now.
        at = now()
        card.recipient_phone = body.recipient_phone
        card.deliver_at = body.deliver_at if body.deliver_at and body.deliver_at > at else at
        recipient = await customer_for(
            db,
            business,
            CustomerIn(
                full_name=body.recipient or body.buyer.full_name, phone=body.recipient_phone
            ),
        )
        words = f' "{body.message}"' if body.message else ""
        await queue(
            db,
            business,
            recipient,
            NotificationKind.NOTICE,
            f"Hola {card.recipient.split()[0]}, {buyer.full_name} te regaló una gift card de "
            f"{amount(card.amount_minor, business.currency)} en {business.name}.{words} "
            f"Tu código: {card.code}. Usalo al reservar en {page_url(settings, business)}",
            card.deliver_at,
        )
    await db.commit()
    return GiftCardBought(
        code=card.code,
        amount_minor=card.amount_minor,
        recipient=card.recipient,
        expires_at=card.expires_at,
    )


@router.post(
    "/businesses/{slug}/packages/{package_id}/buy",
    status_code=status.HTTP_201_CREATED,
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def buy_package(
    slug: str,
    package_id: int,
    body: PackageBuy,
    db: DbSession,
    settings: AppSettings,
    request: Request,
) -> PackageBought:
    """Buy a session package on the page (simulated payment). Booking with the same phone and
    "use my package" spends its sessions. 409 not_for_sale when the business doesn't sell
    packages online."""
    _guard(request, settings, "")
    business = await _business(db, slug)
    if not business.sell_packages:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_for_sale")
    package = await db.scalar(
        select(Package).where(
            Package.id == package_id, Package.business_id == business.id, Package.is_active
        )
    )
    if package is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "package_not_found")
    customer = await customer_for(db, business, body.buyer)
    buyer = customer
    if body.gift_to is not None:
        # A present: the sessions are theirs, and they're told (simulated).
        customer = await customer_for(db, business, body.gift_to)
    owned = CustomerPackage(
        business_id=business.id,
        customer_id=customer.id,
        package_id=package.id,
        sessions_left=package.sessions,
        expires_at=now() + timedelta(days=package.valid_days),
        online=True,
    )
    db.add(owned)
    if body.gift_to is not None:
        words = f' "{body.message}"' if body.message else ""
        await queue(
            db,
            business,
            customer,
            NotificationKind.NOTICE,
            f"Hola {customer.full_name.split()[0]}, {buyer.full_name} te regaló {package.name} "
            f"({package.sessions} sesiones) en {business.name}.{words} Reservá con tu teléfono "
            f"en {page_url(settings, business)} y elegí usar tu bono.",
            now(),
        )
    await db.commit()
    return PackageBought(
        name=package.name, sessions_left=owned.sessions_left, expires_at=owned.expires_at
    )


@router.get("/businesses/{slug}/classes", responses=NOT_FOUND)
async def class_times(
    slug: str, db: DbSession, days: Annotated[int, Query(ge=1, le=14)] = 7
) -> list[ClassTimeRead]:
    """The group classes' times in the next days with places left, earliest first, for the
    page's week of classes."""
    business = await _business(db, slug)
    services = list(
        await db.scalars(
            select(Service)
            .where(
                Service.business_id == business.id,
                Service.is_active,
                Service.online,
                Service.capacity > 1,
                Service.unlisted.is_(False),
            )
            .options(selectinload(Service.resources))
            .order_by(Service.sort_order, Service.id)
            .limit(20)
        )
    )
    if not services:
        return []
    at = now()
    names = {
        r.id: r.name
        for r in await db.scalars(select(Resource).where(Resource.business_id == business.id))
    }
    found: list[ClassTimeRead] = []
    today = _today(business, at)
    for service in services:
        last = window(business, at, service).last_day
        ids = active_resource_ids(service, None)
        price = await base_price(db, service, None)
        for offset in range(days):
            day = today + timedelta(days=offset)
            if day > last:
                break
            for start, free in (await class_slots(db, business, service, day, ids, at)).items():
                for resource_id, left in free:
                    found.append(
                        ClassTimeRead(
                            service_id=service.id,
                            service_name=service.name,
                            resource_id=resource_id,
                            resource_name=names.get(resource_id, ""),
                            starts_at=start,
                            seats_left=left,
                            price_minor=price,
                        )
                    )
    found.sort(key=lambda item: (item.starts_at, item.service_name))
    return found[:200]


@router.get("/businesses/{slug}/open-spots", responses=NOT_FOUND)
async def open_spots(slug: str, db: DbSession) -> list[OpenSpotRead]:
    """Upcoming bookings whose customer looks for people to join (a match short of players),
    with the code to ask the business about it. Nobody's name or phone is shown."""
    business = await _business(db, slug)
    rows = await db.execute(
        select(Booking, Service.name, Resource.name)
        .join(Service, Service.id == Booking.service_id)
        .join(Resource, Resource.id == Booking.resource_id)
        .where(
            Booking.business_id == business.id,
            Booking.open_spots > 0,
            Booking.status.in_(ACTIVE_STATUSES),
            Booking.starts_at > now(),
        )
        .order_by(Booking.starts_at)
        .limit(30)
    )
    return [
        OpenSpotRead(
            service_name=service_name,
            starts_at=booking.starts_at,
            resource_name=resource_name,
            spots=booking.open_spots,
            note=booking.open_note,
            code=booking.code,
        )
        for booking, service_name, resource_name in rows.all()
    ]


@router.post("/bookings/{token}/open-spots", responses=NOT_FOUND)
async def change_open_spots(token: str, body: OpenSpotsChange, db: DbSession) -> PublicBookingRead:
    """The customer says how many people they still look for (0 closes it)."""
    at = now()
    booking = await _booking(db, token)
    if booking.status not in ACTIVE_STATUSES or booking.starts_at <= at:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    booking.open_spots = body.spots
    booking.open_note = body.note if body.spots else ""
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/businesses/{slug}/requests",
    status_code=status.HTTP_201_CREATED,
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def ask_for_time(
    slug: str, body: TimeRequestCreate, db: DbSession, settings: AppSettings, request: Request
) -> WaitlistJoined:
    """Ask for a time of a service that takes requests: the day and part of the day, and the
    business answers with the time. 409 not_requests for a service booked the usual way, and
    past_day for a day gone."""
    _guard(request, settings, body.website)
    business = await _business(db, slug)
    service = await db.scalar(
        select(Service).where(
            Service.id == body.service_id,
            Service.business_id == business.id,
            Service.is_active,
            Service.online,
        )
    )
    if service is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
    if not service.request_only:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_requests")
    if body.day < _today(business, now()):
        raise HTTPException(status.HTTP_409_CONFLICT, "past_day")
    customer = await customer_for(db, business, body.customer)
    db.add(
        WaitlistEntry(
            business_id=business.id,
            service_id=service.id,
            customer_id=customer.id,
            day=body.day,
            part_of_day=body.part_of_day,
            request=True,
            note=body.note,
        )
    )
    await db.commit()
    return WaitlistJoined(service_name=service.name, day=body.day)


@router.post("/bookings/{token}/earlier", responses=NOT_FOUND)
async def wait_for_earlier(token: str, db: DbSession) -> PublicBookingRead:
    """The customer would come earlier: when a time of the same service frees before theirs,
    they get a message (simulated) to move it there. Asking twice takes it off."""
    at = now()
    await expire_holds(db, at)
    booking = await _booking(db, token)
    if booking.status not in ACTIVE_STATUSES or booking.starts_at <= at:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    entry = await db.scalar(select(WaitlistEntry).where(WaitlistEntry.booking_id == booking.id))
    if entry is not None:
        await db.delete(entry)
    else:
        business = await db.get_one(Business, booking.business_id)
        db.add(
            WaitlistEntry(
                business_id=business.id,
                service_id=booking.service_id,
                customer_id=booking.customer_id,
                day=booking.starts_at.astimezone(ZoneInfo(business.timezone)).date(),
                booking_id=booking.id,
            )
        )
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/bookings/{token}/photos",
    status_code=status.HTTP_201_CREATED,
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}, 422: {"model": ErrorRead}},
)
async def add_photo(token: str, body: PhotoUpload, db: DbSession) -> PublicBookingRead:
    """Attach a picture: a reference for the service, or the bank transfer of the deposit. 422
    invalid_photo when it isn't a picture or is over 2 MB; 409 too_many_photos after 3."""
    at = now()
    booking = await _booking(db, token)
    try:
        data = base64.b64decode(body.data, validate=True)
    except (binascii.Error, ValueError) as error:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_photo") from error
    if (
        not data
        or len(data) > MAX_PHOTO_BYTES
        or not data.startswith(SIGNATURES[body.content_type])
    ):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_photo")
    count = await db.scalar(
        select(func.count(BookingPhoto.id)).where(
            BookingPhoto.booking_id == booking.id,
            BookingPhoto.kind.in_((PhotoKind.REFERENCE, PhotoKind.TRANSFER)),
        )
    )
    if (count or 0) >= MAX_PHOTOS:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_photos")
    db.add(
        BookingPhoto(
            business_id=booking.business_id,
            booking_id=booking.id,
            kind=PhotoKind(body.kind),
            content_type=body.content_type,
            data=data,
        )
    )
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/bookings/{token}/tip",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def tip(token: str, body: TipCreate, db: DbSession) -> PublicBookingRead:
    """A tip for a visit the customer came to (simulated payment); it goes to its
    professional in the reports. 409 not_completed before the visit."""
    at = now()
    booking = await _booking(db, token)
    if booking.status != BookingStatus.COMPLETED:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_completed")
    booking.online_tip_minor += body.amount_minor
    await db.commit()
    return await public_view(db, booking, at)


@router.post("/bookings/{token}/forget", responses=NOT_FOUND)
async def ask_to_forget(token: str, db: DbSession) -> PublicBookingRead:
    """The customer asks the business to delete their data; the panel lists the asks."""
    at = now()
    booking = await _booking(db, token)
    customer = await db.get_one(Customer, booking.customer_id)
    customer.deletion_requested_at = customer.deletion_requested_at or at
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/businesses/{slug}/queue",
    status_code=status.HTTP_201_CREATED,
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def join_queue(
    slug: str, body: QueueJoin, db: DbSession, settings: AppSettings, request: Request
) -> QueueJoined:
    """Join the business's line without a booking; the token shows the place in it. 409
    queue_off when the business doesn't keep one, queue_closed when it closed it for today,
    queue_late past its last time and queue_full at its limit."""
    _guard(request, settings, body.website)
    business = await _business(db, slug)
    entry, token = await new_entry(
        db, business, body.name, body.phone, body.preferential, check=True
    )
    ahead = await waiting_ahead(db, business, entry)
    wait = await wait_minutes(db, business, ahead)
    await db.commit()
    return QueueJoined(token=token, position=ahead + 1, number=entry.number, wait_minutes=wait)


@router.get("/queue/{token}", responses=NOT_FOUND)
async def queue_place(token: str, db: DbSession) -> QueuePlace:
    """Where someone is in the line, to check from their phone."""
    entry = await db.scalar(select(QueueEntry).where(QueueEntry.token_hash == hash_token(token)))
    if entry is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    business = await db.get_one(Business, entry.business_id)
    ahead = await waiting_ahead(db, business, entry) if entry.status == QueueStatus.WAITING else 0
    place = QueuePlace(
        business_name=business.name,
        name=entry.name,
        status=entry.status.value,
        ahead=ahead,
        called_at=entry.called_at,
        number=entry.number,
        preferential=entry.preferential,
        wait_minutes=await wait_minutes(db, business, ahead)
        if entry.status == QueueStatus.WAITING
        else 0,
    )
    await db.commit()
    return place


@router.post("/queue/{token}/leave", responses=NOT_FOUND)
async def leave_queue(token: str, db: DbSession) -> QueuePlace:
    entry = await db.scalar(select(QueueEntry).where(QueueEntry.token_hash == hash_token(token)))
    if entry is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    if entry.status == QueueStatus.WAITING:
        entry.status = QueueStatus.LEFT
    await db.commit()
    return await queue_place(token, db)


@router.get("/quotes/{code}", responses=NOT_FOUND)
async def public_quote(code: str, db: DbSession) -> PublicQuoteRead:
    """A quote the business sent, by the code in its link."""
    quote = await db.scalar(select(PriceQuote).where(PriceQuote.code == code.upper()))
    if quote is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "quote_not_found")
    business = await db.get_one(Business, quote.business_id)
    items = [QuoteItem.model_validate(item) for item in quote.items]
    return PublicQuoteRead(
        business_name=business.name,
        business_slug=business.slug,
        customer_name=quote.customer_name.split()[0] if quote.customer_name.split() else "",
        items=items,
        total_minor=sum(item.price_minor for item in items),
        note=quote.note,
        valid_until=quote.valid_until,
        currency=business.currency,
    )
