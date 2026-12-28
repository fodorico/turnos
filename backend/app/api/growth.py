"""Tanda 122: loyalty points, the referral reward, branches, API keys, webhooks, the booking
button for other websites, the customer's own page and the answers report."""

import hashlib
import hmac
import json
import secrets
from datetime import datetime, timedelta
from typing import Annotated, Any

from fastapi import APIRouter, Header, HTTPException, Query, Request, status
from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.auth import AppSettings, CurrentUser, DbSession, OwnerUser
from app.bookings import customer_for, now
from app.models import (
    ApiKey,
    Booking,
    BookingStatus,
    Business,
    Customer,
    CustomerPackage,
    GiftCard,
    Location,
    Package,
    PointEntry,
    PortalCode,
    PortalSession,
    Resource,
    Service,
    Webhook,
    WebhookDelivery,
)
from app.schemas import (
    AnswerCount,
    ApiKeyIn,
    ApiKeyRead,
    EmbedRead,
    LocationIn,
    LocationRead,
    PointEntryRead,
    PointsAdjust,
    PointsHolder,
    PointsRead,
    PointsRedeem,
    PointsReportRead,
    PortalAsk,
    PortalAsked,
    PortalBooking,
    PortalEnter,
    PortalRead,
    PortalSessionRead,
    PortalUpdate,
    ReferrerRead,
    ResourceLocation,
    WebhookDeliveryRead,
    WebhookIn,
    WebhookRead,
)
from app.security import hash_token

router = APIRouter(tags=["growth"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"description": "Not found"}}

ACTIVE = (BookingStatus.PENDING_APPROVAL, BookingStatus.PENDING_DEPOSIT, BookingStatus.CONFIRMED)


async def _business(db: AsyncSession, business_id: int) -> Business:
    return await db.get_one(Business, business_id)


async def _customer(db: AsyncSession, business_id: int, customer_id: int) -> Customer:
    customer = await db.scalar(
        select(Customer).where(Customer.id == customer_id, Customer.business_id == business_id)
    )
    if customer is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    return customer


# Loyalty points


def add_points(
    db: AsyncSession,
    customer: Customer,
    change: int,
    reason: str,
    *,
    booking_id: int | None = None,
    note: str = "",
    by: str = "",
) -> None:
    """Change the customer's points and note why; nothing for a change of 0."""
    if change == 0:
        return
    customer.points = max(0, customer.points + change)
    db.add(
        PointEntry(
            business_id=customer.business_id,
            customer_id=customer.id,
            booking_id=booking_id,
            change=change,
            reason=reason,
            note=note[:200],
            by=by[:120],
        )
    )


async def expire_points(db: AsyncSession, business: Business, customer: Customer) -> None:
    """With an expiry set, points of a customer who hasn't come in that many days go away."""
    if business.points_expire_days <= 0 or customer.points <= 0:
        return
    last = await db.scalar(
        select(func.max(PointEntry.created_at)).where(
            PointEntry.customer_id == customer.id, PointEntry.change > 0
        )
    )
    if last is not None and last < now() - timedelta(days=business.points_expire_days):
        add_points(db, customer, -customer.points, "expire")


def points_value(business: Business, points: int) -> int:
    return points * business.point_value_minor


def can_redeem(business: Business, customer: Customer) -> bool:
    return (
        business.point_value_minor > 0
        and customer.points > 0
        and customer.points >= max(1, business.points_min_redeem)
    )


def visit_points(business: Business, booking: Booking) -> int:
    """Points for an attended booking: per 1000 of what it cost."""
    if business.points_per_thousand <= 0:
        return 0
    major = booking.price_minor // 100
    return major * business.points_per_thousand // 1000


async def on_completed(db: AsyncSession, business: Business, booking: Booking) -> None:
    """An attended booking earns points, and the friend's first visit rewards who brought them."""
    customer = await db.get_one(Customer, booking.customer_id)
    if business.points_per_thousand > 0:
        add_points(db, customer, visit_points(business, booking), "visit", booking_id=booking.id)
        if booking.source == "online" and business.points_online_bonus:
            add_points(db, customer, business.points_online_bonus, "online", booking_id=booking.id)
        local = booking.starts_at.astimezone(_zone(business))
        if business.points_birthday_bonus and customer.birth_month == local.month:
            earned = await db.scalar(
                select(PointEntry.id).where(
                    PointEntry.customer_id == customer.id,
                    PointEntry.reason == "birthday",
                    PointEntry.created_at >= now() - timedelta(days=300),
                )
            )
            if earned is None:
                add_points(
                    db, customer, business.points_birthday_bonus, "birthday", booking_id=booking.id
                )
    if customer.referred_by_id is not None and not customer.referral_rewarded:
        referrer = await db.get(Customer, customer.referred_by_id)
        if referrer is not None and (
            business.referral_reward_minor > 0 or business.points_referral_bonus > 0
        ):
            customer.referral_rewarded = True
            referrer.credit_minor += business.referral_reward_minor
            if business.points_referral_bonus:
                add_points(
                    db,
                    referrer,
                    business.points_referral_bonus,
                    "referral",
                    note=customer.full_name,
                )
            from app.notify import queue

            gift = []
            if business.referral_reward_minor:
                gift.append(f"{_money(business, business.referral_reward_minor)} a tu favor")
            if business.points_referral_bonus:
                gift.append(f"{business.points_referral_bonus} puntos")
            await queue(
                db,
                business,
                referrer,
                _notice_kind(),
                f"¡Gracias por recomendarnos! {customer.full_name.split()[0]} vino a "
                f"{business.name} y te ganaste {' y '.join(gift)}.",
                now(),
            )


async def on_uncompleted(db: AsyncSession, booking: Booking) -> None:
    """Marked attended by mistake: the points it earned go back."""
    earned = await db.scalar(
        select(func.coalesce(func.sum(PointEntry.change), 0)).where(
            PointEntry.booking_id == booking.id,
            PointEntry.reason.in_(("visit", "online", "birthday", "undo")),
        )
    )
    if earned:
        customer = await db.get_one(Customer, booking.customer_id)
        add_points(db, customer, -int(earned), "undo", booking_id=booking.id)


def _notice_kind() -> Any:
    from app.models import NotificationKind

    return NotificationKind.NOTICE


def _zone(business: Business) -> Any:
    from zoneinfo import ZoneInfo

    return ZoneInfo(business.timezone)


def _money(business: Business, minor: int) -> str:
    whole = f"{minor // 100:,}".replace(",", ".")
    cents = minor % 100
    return f"$ {whole}" + (f",{cents:02d}" if cents else "")


def _points_read(business: Business, customer: Customer, entries: list[PointEntry]) -> PointsRead:
    return PointsRead(
        points=customer.points,
        value_minor=points_value(business, customer.points),
        can_redeem=can_redeem(business, customer),
        entries=[PointEntryRead.model_validate(e) for e in entries],
    )


@router.get("/api/customers/{customer_id}/points", responses=NOT_FOUND)
async def customer_points(customer_id: int, user: CurrentUser, db: DbSession) -> PointsRead:
    """The customer's points, what they're worth and how they came, newest first."""
    business = await _business(db, user.business_id)
    customer = await _customer(db, business.id, customer_id)
    await expire_points(db, business, customer)
    await db.commit()
    entries = list(
        await db.scalars(
            select(PointEntry)
            .where(PointEntry.customer_id == customer.id)
            .order_by(PointEntry.created_at.desc(), PointEntry.id.desc())
            .limit(50)
        )
    )
    return _points_read(business, customer, entries)


@router.post("/api/customers/{customer_id}/points", responses=NOT_FOUND)
async def adjust_points(
    customer_id: int, body: PointsAdjust, user: CurrentUser, db: DbSession
) -> PointsRead:
    """Give or take points by hand, with a note. 422 no_change."""
    business = await _business(db, user.business_id)
    customer = await _customer(db, business.id, customer_id)
    if body.change == 0:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "no_change")
    add_points(db, customer, body.change, "adjust", note=body.note, by=user.full_name)
    await db.commit()
    return await customer_points(customer_id, user, db)


async def redeem(
    db: AsyncSession, business: Business, customer: Customer, points: int | None
) -> int:
    """Turn points into credit; answers the credit added. 409 points_off or not_enough_points."""
    if business.point_value_minor <= 0:
        raise HTTPException(status.HTTP_409_CONFLICT, "points_off")
    use = customer.points if points is None else points
    if use <= 0 or use > customer.points or use < max(1, business.points_min_redeem):
        raise HTTPException(status.HTTP_409_CONFLICT, "not_enough_points")
    credit = points_value(business, use)
    add_points(db, customer, -use, "redeem")
    customer.credit_minor += credit
    return credit


@router.post("/api/customers/{customer_id}/points/redeem", responses=NOT_FOUND)
async def redeem_points(
    customer_id: int, body: PointsRedeem, user: CurrentUser, db: DbSession
) -> PointsRead:
    """The team turns the customer's points into credit for their next bookings."""
    business = await _business(db, user.business_id)
    customer = await _customer(db, business.id, customer_id)
    await redeem(db, business, customer, body.points)
    await db.commit()
    return await customer_points(customer_id, user, db)


@router.get("/api/reports/points")
async def points_report(user: CurrentUser, db: DbSession) -> PointsReportRead:
    """Points still to use (and what they're worth), earned, used and expired, and who has most."""
    business = await _business(db, user.business_id)
    outstanding = int(
        await db.scalar(
            select(func.coalesce(func.sum(Customer.points), 0)).where(
                Customer.business_id == business.id
            )
        )
        or 0
    )
    sums = dict(
        (
            await db.execute(
                select(PointEntry.reason, func.sum(PointEntry.change))
                .where(PointEntry.business_id == business.id)
                .group_by(PointEntry.reason)
            )
        ).all()
    )
    earned = sum(
        int(v) for k, v in sums.items() if k in ("visit", "online", "birthday", "referral")
    )
    top = await db.scalars(
        select(Customer)
        .where(Customer.business_id == business.id, Customer.points > 0)
        .order_by(Customer.points.desc())
        .limit(10)
    )
    return PointsReportRead(
        currency=business.currency,
        outstanding=outstanding,
        outstanding_minor=points_value(business, outstanding),
        earned=earned,
        redeemed=-int(sums.get("redeem", 0) or 0),
        expired=-int(sums.get("expire", 0) or 0),
        top=[PointsHolder(customer_id=c.id, name=c.full_name, points=c.points) for c in top],
    )


@router.get("/api/reports/referrers")
async def referrers_report(user: CurrentUser, db: DbSession) -> list[ReferrerRead]:
    """Who brought most new customers, how many came, and the credit they earned for it."""
    business = await _business(db, user.business_id)
    friend = select(Customer).where(
        Customer.business_id == business.id, Customer.referred_by_id.is_not(None)
    )
    by: dict[int, list[Customer]] = {}
    for c in await db.scalars(friend):
        assert c.referred_by_id is not None
        by.setdefault(c.referred_by_id, []).append(c)
    out = []
    for referrer_id, friends in by.items():
        referrer = await db.get(Customer, referrer_id)
        if referrer is None:
            continue
        came = sum(1 for f in friends if f.referral_rewarded)
        out.append(
            ReferrerRead(
                customer_id=referrer.id,
                name=referrer.full_name,
                friends=len(friends),
                first_visits=came,
                rewards_minor=came * business.referral_reward_minor,
            )
        )
    return sorted(out, key=lambda r: (-r.friends, r.name))[:20]


# Branches


def _location_read(location: Location, resources: int = 0) -> LocationRead:
    read = LocationRead.model_validate(location)
    read.resources = resources
    return read


@router.get("/api/locations")
async def list_locations(user: CurrentUser, db: DbSession) -> list[LocationRead]:
    counts = dict(
        (
            await db.execute(
                select(Resource.location_id, func.count(Resource.id))
                .where(Resource.business_id == user.business_id)
                .group_by(Resource.location_id)
            )
        ).all()
    )
    locations = await db.scalars(
        select(Location)
        .where(Location.business_id == user.business_id)
        .order_by(Location.sort_order, Location.id)
    )
    return [_location_read(loc, int(counts.get(loc.id, 0))) for loc in locations]


@router.post("/api/locations", status_code=status.HTTP_201_CREATED)
async def create_location(body: LocationIn, user: OwnerUser, db: DbSession) -> LocationRead:
    """A branch: its name, address, phone and a note. 409 too_many_locations past 20."""
    count = await db.scalar(
        select(func.count(Location.id)).where(Location.business_id == user.business_id)
    )
    if (count or 0) >= 20:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_locations")
    location = Location(business_id=user.business_id, **body.model_dump())
    db.add(location)
    await db.commit()
    return _location_read(location)


async def _location(db: AsyncSession, business_id: int, location_id: int) -> Location:
    location = await db.scalar(
        select(Location).where(Location.id == location_id, Location.business_id == business_id)
    )
    if location is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "location_not_found")
    return location


@router.put("/api/locations/{location_id}", responses=NOT_FOUND)
async def update_location(
    location_id: int, body: LocationIn, user: OwnerUser, db: DbSession
) -> LocationRead:
    location = await _location(db, user.business_id, location_id)
    for field, value in body.model_dump().items():
        setattr(location, field, value)
    await db.commit()
    return _location_read(location)


@router.delete(
    "/api/locations/{location_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND
)
async def delete_location(location_id: int, user: OwnerUser, db: DbSession) -> None:
    """Its professionals stay, without a branch."""
    location = await _location(db, user.business_id, location_id)
    await db.delete(location)
    await db.commit()


@router.put("/api/resources/{resource_id}/location", responses=NOT_FOUND)
async def set_resource_location(
    resource_id: int, body: ResourceLocation, user: OwnerUser, db: DbSession
) -> dict[str, int | None]:
    """Where the professional works; none takes them out of every branch."""
    resource = await db.scalar(
        select(Resource).where(Resource.id == resource_id, Resource.business_id == user.business_id)
    )
    if resource is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
    if body.location_id is not None:
        await _location(db, user.business_id, body.location_id)
    resource.location_id = body.location_id
    await db.commit()
    return {"resource_id": resource.id, "location_id": resource.location_id}


async def location_of(db: AsyncSession, resource_id: int) -> Location | None:
    location_id = await db.scalar(select(Resource.location_id).where(Resource.id == resource_id))
    if location_id is None:
        return None
    return await db.get(Location, location_id)


async def location_line(db: AsyncSession, booking: Booking) -> str:
    """For the messages: the branch the booking is at, its address and its note."""
    location = await location_of(db, booking.resource_id)
    if location is None:
        return ""
    parts = [f" Sede: {location.name}"]
    if location.address:
        parts.append(f", {location.address}")
    parts.append(".")
    if location.note:
        parts.append(f" {location.note}")
    return "".join(parts)


@router.get("/api/reports/locations")
async def locations_report(
    user: CurrentUser,
    db: DbSession,
    from_: Annotated[datetime, Query(alias="from")],
    to: Annotated[datetime, Query()],
) -> list[dict[str, Any]]:
    """Attended bookings and money by branch between two times."""
    rows = (
        await db.execute(
            select(Location.name, func.count(Booking.id), func.sum(Booking.price_minor))
            .join(Resource, Resource.location_id == Location.id)
            .join(Booking, Booking.resource_id == Resource.id)
            .where(
                Location.business_id == user.business_id,
                Booking.status == BookingStatus.COMPLETED,
                Booking.starts_at >= from_,
                Booking.starts_at < to,
            )
            .group_by(Location.name)
        )
    ).all()
    return [
        {"location": name, "bookings": int(count), "revenue_minor": int(total or 0)}
        for name, count, total in rows
    ]


# API keys and the read-only API


@router.get("/api/api-keys")
async def list_api_keys(user: OwnerUser, db: DbSession) -> list[ApiKeyRead]:
    keys = await db.scalars(
        select(ApiKey).where(ApiKey.business_id == user.business_id).order_by(ApiKey.id.desc())
    )
    return [
        ApiKeyRead(
            id=k.id,
            name=k.name,
            prefix=k.prefix,
            last_used_at=k.last_used_at,
            revoked_at=k.revoked_at,
            created_at=k.created_at,
        )
        for k in keys
    ]


@router.post("/api/api-keys", status_code=status.HTTP_201_CREATED)
async def create_api_key(body: ApiKeyIn, user: OwnerUser, db: DbSession) -> ApiKeyRead:
    """A key for another program to read the agenda; the whole key is shown only now. 409
    too_many_keys past 10 active ones."""
    active = await db.scalar(
        select(func.count(ApiKey.id)).where(
            ApiKey.business_id == user.business_id, ApiKey.revoked_at.is_(None)
        )
    )
    if (active or 0) >= 10:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_keys")
    raw = "tk_" + secrets.token_urlsafe(30)
    key = ApiKey(
        business_id=user.business_id, name=body.name, prefix=raw[:10], key_hash=hash_token(raw)
    )
    db.add(key)
    await db.commit()
    return ApiKeyRead(
        id=key.id,
        name=key.name,
        prefix=key.prefix,
        last_used_at=None,
        revoked_at=None,
        created_at=key.created_at,
        key=raw,
    )


@router.post("/api/api-keys/{key_id}/revoke", responses=NOT_FOUND)
async def revoke_api_key(key_id: int, user: OwnerUser, db: DbSession) -> dict[str, bool]:
    key = await db.scalar(
        select(ApiKey).where(ApiKey.id == key_id, ApiKey.business_id == user.business_id)
    )
    if key is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "key_not_found")
    key.revoked_at = key.revoked_at or now()
    await db.commit()
    return {"revoked": True}


async def _api_business(db: AsyncSession, authorization: str | None) -> Business:
    """The business of a valid key in `Authorization: Bearer tk_…`. 401 invalid_key."""
    raw = (authorization or "").removeprefix("Bearer ").strip()
    if not raw.startswith("tk_"):
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "invalid_key")
    key = await db.scalar(
        select(ApiKey).where(ApiKey.key_hash == hash_token(raw), ApiKey.revoked_at.is_(None))
    )
    if key is None:
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "invalid_key")
    key.last_used_at = now()
    await db.commit()
    return await db.get_one(Business, key.business_id)


def booking_payload(
    booking: Booking, customer: Customer | None, service: Service | None
) -> dict[str, Any]:
    return {
        "id": booking.id,
        "status": str(booking.status),
        "starts_at": booking.starts_at.isoformat(),
        "ends_at": booking.ends_at.isoformat(),
        "service_id": booking.service_id,
        "service_name": service.name if service else "",
        "resource_id": booking.resource_id,
        "customer_id": booking.customer_id,
        "customer_name": customer.full_name if customer else "",
        "customer_phone": customer.phone if customer else "",
        "price_minor": booking.price_minor,
        "deposit_minor": booking.deposit_minor,
        "deposit_paid": booking.deposit_paid,
    }


@router.get("/api/v1/bookings")
async def api_bookings(
    db: DbSession,
    from_: Annotated[datetime, Query(alias="from")],
    to: Annotated[datetime, Query()],
    authorization: Annotated[str | None, Header()] = None,
) -> list[dict[str, Any]]:
    """For another program, with an API key: the bookings starting between two times (at most
    31 days, 500 bookings). 422 range_too_long."""
    business = await _api_business(db, authorization)
    if to - from_ > timedelta(days=31) or to <= from_:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "range_too_long")
    bookings = list(
        await db.scalars(
            select(Booking)
            .where(
                Booking.business_id == business.id,
                Booking.starts_at >= from_,
                Booking.starts_at < to,
            )
            .order_by(Booking.starts_at)
            .limit(500)
        )
    )
    out = []
    for b in bookings:
        out.append(
            booking_payload(
                b, await db.get(Customer, b.customer_id), await db.get(Service, b.service_id)
            )
        )
    return out


@router.get("/api/v1/services")
async def api_services(
    db: DbSession, authorization: Annotated[str | None, Header()] = None
) -> list[dict[str, Any]]:
    business = await _api_business(db, authorization)
    services = await db.scalars(
        select(Service).where(Service.business_id == business.id, Service.is_active)
    )
    return [
        {
            "id": s.id,
            "name": s.name,
            "duration_minutes": s.duration_minutes,
            "price_minor": s.price_minor,
        }
        for s in services
    ]


@router.get("/api/v1/customers")
async def api_customers(
    db: DbSession,
    authorization: Annotated[str | None, Header()] = None,
    offset: Annotated[int, Query(ge=0)] = 0,
) -> list[dict[str, Any]]:
    """Customers 200 at a time, oldest first."""
    business = await _api_business(db, authorization)
    customers = await db.scalars(
        select(Customer)
        .where(Customer.business_id == business.id)
        .order_by(Customer.id)
        .offset(offset)
        .limit(200)
    )
    return [
        {"id": c.id, "full_name": c.full_name, "phone": c.phone, "email": c.email or ""}
        for c in customers
    ]


# Webhooks (simulated: each event is kept with its body and signature, nothing is sent)


def _webhook_read(hook: Webhook, deliveries: int = 0) -> WebhookRead:
    return WebhookRead(
        id=hook.id,
        url=hook.url,
        events=list(hook.events),
        secret=hook.secret,
        is_active=hook.is_active,
        created_at=hook.created_at,
        deliveries=deliveries,
    )


@router.get("/api/webhooks")
async def list_webhooks(user: OwnerUser, db: DbSession) -> list[WebhookRead]:
    counts = dict(
        (
            await db.execute(
                select(WebhookDelivery.webhook_id, func.count(WebhookDelivery.id)).group_by(
                    WebhookDelivery.webhook_id
                )
            )
        ).all()
    )
    hooks = await db.scalars(
        select(Webhook).where(Webhook.business_id == user.business_id).order_by(Webhook.id)
    )
    return [_webhook_read(h, int(counts.get(h.id, 0))) for h in hooks]


@router.post("/api/webhooks", status_code=status.HTTP_201_CREATED)
async def create_webhook(body: WebhookIn, user: OwnerUser, db: DbSession) -> WebhookRead:
    """An https address told about the events chosen. 409 too_many_webhooks past 5."""
    count = await db.scalar(
        select(func.count(Webhook.id)).where(Webhook.business_id == user.business_id)
    )
    if (count or 0) >= 5:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_webhooks")
    hook = Webhook(
        business_id=user.business_id,
        url=body.url,
        events=list(dict.fromkeys(body.events)),
        secret="whsec_" + secrets.token_hex(16),
        is_active=body.is_active,
    )
    db.add(hook)
    await db.commit()
    return _webhook_read(hook)


async def _webhook(db: AsyncSession, business_id: int, hook_id: int) -> Webhook:
    hook = await db.scalar(
        select(Webhook).where(Webhook.id == hook_id, Webhook.business_id == business_id)
    )
    if hook is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "webhook_not_found")
    return hook


@router.put("/api/webhooks/{hook_id}", responses=NOT_FOUND)
async def update_webhook(
    hook_id: int, body: WebhookIn, user: OwnerUser, db: DbSession
) -> WebhookRead:
    hook = await _webhook(db, user.business_id, hook_id)
    hook.url = body.url
    hook.events = list(dict.fromkeys(body.events))
    hook.is_active = body.is_active
    await db.commit()
    return _webhook_read(hook)


@router.delete(
    "/api/webhooks/{hook_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND
)
async def delete_webhook(hook_id: int, user: OwnerUser, db: DbSession) -> None:
    hook = await _webhook(db, user.business_id, hook_id)
    await db.delete(hook)
    await db.commit()


def sign(secret: str, body: dict[str, Any]) -> str:
    raw = json.dumps(body, separators=(",", ":"), sort_keys=True).encode()
    return "sha256=" + hmac.new(secret.encode(), raw, hashlib.sha256).hexdigest()


def _deliver(db: AsyncSession, hook: Webhook, event: str, data: dict[str, Any]) -> None:
    body = {"event": event, "sent_at": now().isoformat(), "data": data}
    db.add(
        WebhookDelivery(
            webhook_id=hook.id, event=event, payload=body, signature=sign(hook.secret, body)
        )
    )


@router.post("/api/webhooks/{hook_id}/test", responses=NOT_FOUND)
async def test_webhook(hook_id: int, user: OwnerUser, db: DbSession) -> WebhookDeliveryRead:
    """A sample event, kept like a real one."""
    hook = await _webhook(db, user.business_id, hook_id)
    _deliver(db, hook, "test", {"message": "Prueba desde el panel"})
    await db.commit()
    delivery = await db.scalar(
        select(WebhookDelivery)
        .where(WebhookDelivery.webhook_id == hook.id)
        .order_by(WebhookDelivery.id.desc())
        .limit(1)
    )
    assert delivery is not None
    return WebhookDeliveryRead.model_validate(delivery, from_attributes=True)


@router.get("/api/webhooks/{hook_id}/deliveries", responses=NOT_FOUND)
async def webhook_deliveries(
    hook_id: int, user: OwnerUser, db: DbSession
) -> list[WebhookDeliveryRead]:
    hook = await _webhook(db, user.business_id, hook_id)
    rows = await db.scalars(
        select(WebhookDelivery)
        .where(WebhookDelivery.webhook_id == hook.id)
        .order_by(WebhookDelivery.id.desc())
        .limit(30)
    )
    return [WebhookDeliveryRead.model_validate(d, from_attributes=True) for d in rows]


async def emit(db: AsyncSession, booking: Booking, event: str) -> None:
    """Keep the event for each active webhook of the business that asked for it."""
    hooks = list(
        await db.scalars(
            select(Webhook).where(
                Webhook.business_id == booking.business_id, Webhook.is_active.is_(True)
            )
        )
    )
    wanted = [h for h in hooks if event in h.events]
    if not wanted:
        return
    data = booking_payload(
        booking,
        await db.get(Customer, booking.customer_id),
        await db.get(Service, booking.service_id),
    )
    for hook in wanted:
        _deliver(db, hook, event, data)


# The booking button for other websites


@router.get("/api/embed")
async def embed_code(user: CurrentUser, db: DbSession, settings: AppSettings) -> EmbedRead:
    """What to paste on another website: the page in a frame, or a floating button."""
    business = await _business(db, user.business_id)
    base = str(settings.public_web_url).rstrip("/")
    url = f"{base}/embed/{business.slug}"
    label = business.embed_label or "Reservar turno"
    color = business.embed_color or "#4F46E5"
    iframe = (
        f'<iframe src="{url}" title="{business.name}" style="width:100%;min-height:720px;'
        f'border:0;border-radius:12px" loading="lazy"></iframe>'
    )
    button = (
        f'<a href="{base}/{business.slug}" target="_blank" rel="noopener" '
        f'style="position:fixed;right:20px;bottom:20px;z-index:9999;padding:14px 22px;'
        f"border-radius:999px;background:{color};color:#fff;font:600 16px sans-serif;"
        f'text-decoration:none;box-shadow:0 6px 20px rgba(0,0,0,.25)">{label}</a>'
    )
    return EmbedRead(url=url, iframe=iframe, button=button)


# The customer's own page: a code to their phone (simulated), then their bookings and points


PORTAL_HOURS = 24


async def _public_business(db: AsyncSession, slug: str) -> Business:
    business = await db.scalar(select(Business).where(Business.slug == slug))
    if business is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "business_not_found")
    if not business.customer_portal:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "portal_off")
    return business


@router.post("/api/public/businesses/{slug}/portal/code")
async def portal_code(
    slug: str, body: PortalAsk, db: DbSession, request: Request, settings: AppSettings
) -> PortalAsked:
    """Send a 6-digit code to the customer's phone (simulated: it goes to the outbox). It
    answers the same whether or not the phone is a customer's, so nobody learns who is."""
    from app.api.public import _guard
    from app.models import NotificationKind
    from app.notify import queue

    _guard(request, settings, "")
    business = await _public_business(db, slug)
    customer = await db.scalar(
        select(Customer).where(Customer.business_id == business.id, Customer.phone == body.phone)
    )
    if customer is None:
        return PortalAsked(sent=True)
    code = f"{secrets.randbelow(1_000_000):06d}"
    db.add(
        PortalCode(
            business_id=business.id,
            customer_id=customer.id,
            code_hash=hash_token(f"{customer.id}:{code}"),
            expires_at=now() + timedelta(minutes=10),
        )
    )
    await queue(
        db,
        business,
        customer,
        NotificationKind.NOTICE,
        f"Tu código para entrar a tu cuenta en {business.name}: {code}. Vence en 10 minutos.",
        now(),
    )
    await db.commit()
    return PortalAsked(sent=True, demo_code=code if settings.payment_provider == "mock" else "")


@router.post("/api/public/businesses/{slug}/portal/enter")
async def portal_enter(
    slug: str, body: PortalEnter, db: DbSession, request: Request, settings: AppSettings
) -> PortalSessionRead:
    """The code opens the customer's page for a day. 401 wrong_code (5 tries per code)."""
    from app.api.public import _guard

    _guard(request, settings, "")
    business = await _public_business(db, slug)
    customer = await db.scalar(
        select(Customer).where(Customer.business_id == business.id, Customer.phone == body.phone)
    )
    if customer is None:
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "wrong_code")
    code = await db.scalar(
        select(PortalCode)
        .where(
            PortalCode.customer_id == customer.id,
            PortalCode.used_at.is_(None),
            PortalCode.expires_at > now(),
        )
        .order_by(PortalCode.id.desc())
        .limit(1)
    )
    if code is None or code.tries >= 5:
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "wrong_code")
    if not hmac.compare_digest(code.code_hash, hash_token(f"{customer.id}:{body.code}")):
        code.tries += 1
        await db.commit()
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "wrong_code")
    code.used_at = now()
    token = secrets.token_urlsafe(32)
    db.add(
        PortalSession(
            business_id=business.id,
            customer_id=customer.id,
            token_hash=hash_token(token),
            expires_at=now() + timedelta(hours=PORTAL_HOURS),
        )
    )
    await db.commit()
    return PortalSessionRead(token=token)


async def _portal_customer(
    db: AsyncSession, slug: str, authorization: str | None
) -> tuple[Business, Customer]:
    business = await _public_business(db, slug)
    raw = (authorization or "").removeprefix("Bearer ").strip()
    session = await db.scalar(
        select(PortalSession).where(
            PortalSession.token_hash == hash_token(raw),
            PortalSession.business_id == business.id,
            PortalSession.expires_at > now(),
        )
    )
    if not raw or session is None:
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "portal_expired")
    return business, await db.get_one(Customer, session.customer_id)


@router.get("/api/public/businesses/{slug}/portal")
async def portal(
    slug: str, db: DbSession, authorization: Annotated[str | None, Header()] = None
) -> PortalRead:
    """The signed-in customer's page: bookings ahead and past, points, credit, code and gifts."""
    business, customer = await _portal_customer(db, slug, authorization)
    await expire_points(db, business, customer)
    await db.commit()
    rows = (
        await db.execute(
            select(Booking, Service.name, Resource.name, Resource.location_id)
            .join(Service, Service.id == Booking.service_id)
            .join(Resource, Resource.id == Booking.resource_id)
            .where(Booking.customer_id == customer.id)
            .order_by(Booking.starts_at.desc())
            .limit(60)
        )
    ).all()
    locations = {
        loc.id: loc.name
        for loc in await db.scalars(select(Location).where(Location.business_id == business.id))
    }
    at = now()
    upcoming, past = [], []
    for booking, service_name, resource_name, location_id in rows:
        item = PortalBooking(
            service_name=service_name,
            resource_name=resource_name,
            starts_at=booking.starts_at,
            status=str(booking.status),
            price_minor=booking.price_minor,
            location_name=locations.get(location_id, "") if location_id else "",
        )
        if booking.starts_at > at and booking.status in ACTIVE:
            upcoming.append(item)
        else:
            past.append(item)
    friends = await db.scalar(
        select(func.count(Customer.id)).where(Customer.referred_by_id == customer.id)
    )
    cards = await db.scalars(
        select(GiftCard).where(
            GiftCard.business_id == business.id,
            GiftCard.recipient_phone == customer.phone,
            GiftCard.balance_minor > 0,
        )
    )
    packs = (
        await db.execute(
            select(Package.name, CustomerPackage.sessions_left)
            .join(Package, Package.id == CustomerPackage.package_id)
            .where(
                CustomerPackage.customer_id == customer.id,
                CustomerPackage.sessions_left > 0,
                CustomerPackage.expires_at > at,
            )
        )
    ).all()
    return PortalRead(
        business_name=business.name,
        currency=business.currency,
        full_name=customer.full_name,
        phone=customer.phone,
        email=customer.email or "",
        contact_preference=customer.contact_preference or "",
        upcoming=sorted(upcoming, key=lambda b: b.starts_at),
        past=past[:20],
        points=customer.points,
        point_value_minor=business.point_value_minor,
        can_redeem=can_redeem(business, customer),
        credit_minor=customer.credit_minor,
        referral_code=customer.referral_code if business.referral_percent > 0 else "",
        friends=int(friends or 0),
        gift_cards=[f"{c.code} · {_money(business, c.balance_minor)}" for c in cards],
        packages=[f"{name}: {left}" for name, left in packs],
    )


@router.post("/api/public/businesses/{slug}/portal/redeem")
async def portal_redeem(
    slug: str,
    body: PointsRedeem,
    db: DbSession,
    authorization: Annotated[str | None, Header()] = None,
) -> PortalRead:
    """The customer turns their points into credit for their next bookings."""
    business, customer = await _portal_customer(db, slug, authorization)
    await redeem(db, business, customer, body.points)
    await db.commit()
    return await portal(slug, db, authorization)


@router.patch("/api/public/businesses/{slug}/portal")
async def portal_update(
    slug: str,
    body: PortalUpdate,
    db: DbSession,
    authorization: Annotated[str | None, Header()] = None,
) -> PortalRead:
    """The customer fixes their email or how they want to be told."""
    _, customer = await _portal_customer(db, slug, authorization)
    if body.email is not None:
        customer.email = body.email or None
    if body.contact_preference is not None:
        customer.contact_preference = body.contact_preference
    await db.commit()
    return await portal(slug, db, authorization)


@router.post("/api/public/businesses/{slug}/portal/out")
async def portal_out(
    slug: str, db: DbSession, authorization: Annotated[str | None, Header()] = None
) -> dict[str, bool]:
    raw = (authorization or "").removeprefix("Bearer ").strip()
    session = await db.scalar(
        select(PortalSession).where(PortalSession.token_hash == hash_token(raw))
    )
    if session is not None:
        await db.delete(session)
        await db.commit()
    return {"out": True}


# Answers to the services' questions


@router.get("/api/reports/answers")
async def answers_report(user: CurrentUser, db: DbSession) -> list[AnswerCount]:
    """For questions with choices or a yes/no, how many gave each answer (last 500 bookings)."""
    services = {
        s.id: s
        for s in await db.scalars(select(Service).where(Service.business_id == user.business_id))
    }
    closed = {
        (sid, str(q.get("label", "")))
        for sid, s in services.items()
        for q in s.questions
        if q.get("kind") in ("choice", "yes_no")
    }
    rows = await db.scalars(
        select(Booking)
        .where(Booking.business_id == user.business_id, Booking.answers != [])
        .order_by(Booking.id.desc())
        .limit(500)
    )
    counts: dict[tuple[int, str, str], int] = {}
    for b in rows:
        for a in b.answers or []:
            key = (b.service_id, str(a.get("question", "")))
            if key in closed and a.get("answer"):
                k = (b.service_id, key[1], str(a["answer"]))
                counts[k] = counts.get(k, 0) + 1
    return [
        AnswerCount(service_name=services[sid].name, question=q, answer=ans, count=n)
        for (sid, q, ans), n in sorted(counts.items(), key=lambda kv: (-kv[1], kv[0]))
    ]


__all__ = ["customer_for"]
