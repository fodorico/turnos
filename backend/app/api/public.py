"""The booking page: no account needed. Customers find a business by its slug, see free times,
book, pay the deposit and manage their booking with the private link they get."""

import secrets
import time
from datetime import UTC, date, datetime, timedelta
from typing import Annotated, Any, Literal
from zoneinfo import ZoneInfo

import segno
from fastapi import APIRouter, HTTPException, Query, Request, Response, status
from sqlalchemy import func, literal, or_, select, update
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app import ics
from app.api.deps import Payments
from app.api.toolbox import (
    new_customers_on,
    no_show_count,
    own_terms,
    tier_percent_for,
    unpaid_charges,
)
from app.auth import AppSettings, DbSession
from app.availability import day_bounds
from app.bookings import (
    active_resource_ids,
    answers_for,
    bookable_service,
    came_before,
    can_change,
    can_pay_rest,
    check_booking_limit,
    check_daily_limit,
    check_days_between,
    check_first_visit,
    check_one_per_day,
    check_online_caps,
    class_slots,
    create_online_booking,
    customer_for,
    day_is_full,
    expire_holds,
    full_payment_discount,
    no_show_rule_for,
    now,
    pick_resource,
    public_view,
    refund_on_cancel,
    rest_due,
    save_booking,
    start_checkout,
    start_rest_checkout,
    take_seats,
    window,
)
from app.club import active_membership, local_day, member_percent_for
from app.config import Settings
from app.limits import RateLimiter
from app.models import (
    ACTIVE_STATUSES,
    Booking,
    BookingStatus,
    Business,
    CancelledBy,
    Closure,
    Coupon,
    Customer,
    GiftCard,
    Location,
    MembershipPlan,
    NoShowRule,
    Notification,
    OneTimeLink,
    Package,
    PriceRule,
    Product,
    Resource,
    Review,
    Service,
    ServiceExtra,
    TimeOff,
    WaitlistEntry,
    WorkingHours,
)
from app.notify import (
    booking_changed,
    manage_url,
    page_url,
    schedule_birthday,
    tell_team_arrived,
    tell_team_new_booking,
)
from app.pause import refresh_pause
from app.payments import PaymentProvider
from app.pricing import (
    adjustment,
    base_price,
    chosen_extras,
    group_discount,
    price_at,
    resource_prices,
    rule_at,
    rules_for,
    virtual_extras,
)
from app.receipts import receipt
from app.sales import (
    Credits,
    check_coupon_for,
    check_coupon_terms,
    find_coupon,
    find_gift_card,
    normalize_code,
    usable_package,
)
from app.schemas import (
    AvailabilityRead,
    BookingMove,
    CancelBody,
    CheckedIn,
    CheckIn,
    ErrorRead,
    ExtraRead,
    FaqItem,
    FreeDayRead,
    FreeDaysRead,
    GiftCardBalance,
    GiftCardCheck,
    HoursRange,
    LocationRead,
    MessagesChoice,
    NextFreeRead,
    NoteChange,
    OtherBookingRead,
    PointsRedeem,
    PostItem,
    ProductPick,
    ProposalAnswer,
    PublicBookingCreate,
    PublicBookingCreated,
    PublicBookingRead,
    PublicBusinessRead,
    PublicClosureRead,
    PublicPackage,
    PublicProduct,
    PublicPromo,
    PublicResourceRead,
    PublicReviewRead,
    PublicReviewsPage,
    PublicServiceRead,
    Question,
    QuoteCreate,
    QuoteRead,
    ReceiptRead,
    ReviewCreate,
    RunningLate,
    ShortcutItem,
    SlotRead,
    SoonestRead,
    VariantItem,
    WaitlistCreate,
    WaitlistJoined,
    ZoneItem,
)
from app.security import hash_token

router = APIRouter(prefix="/api/public", tags=["public"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}


def _guard(request: Request, settings: Settings, website: str) -> None:
    """Against bots: a hidden field people never see must stay empty (400 spam_suspected), and
    one address gets so many bookings and sign-ups a window (429 too_many_requests)."""
    if website:
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "spam_suspected")
    limiter: RateLimiter = request.app.state.booking_limiter
    address = request.client.host if request.client else "unknown"
    window = settings.public_bookings_window_minutes * 60
    if not limiter.allow(address, settings.public_bookings_per_window, window, time.monotonic()):
        raise HTTPException(status.HTTP_429_TOO_MANY_REQUESTS, "too_many_requests")


async def _business(db: DbSession, slug: str) -> Business:
    business = await db.scalar(select(Business).where(Business.slug == slug))
    if business is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "business_not_found")
    return business


async def _booking(db: DbSession, token: str) -> Booking:
    booking = await db.scalar(
        select(Booking).where(Booking.manage_token_hash == hash_token(token)).with_for_update()
    )
    if booking is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "booking_not_found")
    return booking


def opening_hours(hours: list[WorkingHours]) -> list[HoursRange]:
    """The ranges of several people's weekly hours, joined where they overlap or touch, by
    weekday and start."""
    joined: list[HoursRange] = []
    for item in sorted(hours, key=lambda h: (h.weekday, h.starts)):
        last = joined[-1] if joined else None
        if last is not None and last.weekday == item.weekday and item.starts <= last.ends:
            last.ends = max(last.ends, item.ends)
        else:
            joined.append(HoursRange(weekday=item.weekday, starts=item.starts, ends=item.ends))
    return joined


@router.get("/businesses/{slug}", responses=NOT_FOUND)
async def get_public_business(slug: str, db: DbSession) -> PublicBusinessRead:
    from app.api.flows import delay_today, finder_for

    """The business and what it offers: active services customers book online, with the
    resources that give them."""
    business = await _business(db, slug)
    from app.api.flows import apply_due_prices

    if refresh_pause(business, now()) | bool(await apply_due_prices(db, business, now())):
        await db.commit()
    services = list(
        await db.scalars(
            select(Service)
            .where(Service.business_id == business.id, Service.is_active, Service.online)
            .options(selectinload(Service.resources))
            .order_by(Service.featured.desc(), Service.sort_order, Service.id)
        )
    )
    names = dict(
        (
            await db.execute(
                select(Service.id, Service.name).where(Service.business_id == business.id)
            )
        ).all()
    )
    since = now() - timedelta(days=60)
    booked = (
        await db.execute(
            select(Booking.service_id, func.count(Booking.id))
            .where(
                Booking.business_id == business.id,
                Booking.created_at >= since,
                Booking.status.not_in([BookingStatus.CANCELLED, BookingStatus.EXPIRED]),
            )
            .group_by(Booking.service_id)
            .order_by(func.count(Booking.id).desc(), Booking.service_id)
            .limit(1)
        )
    ).first()
    popular_id = booked[0] if booked is not None and booked[1] >= 3 else None
    extras: dict[int, list[ServiceExtra]] = {}
    for extra in await db.scalars(
        select(ServiceExtra)
        .where(ServiceExtra.business_id == business.id, ServiceExtra.is_active)
        .order_by(ServiceExtra.id)
    ):
        extras.setdefault(extra.service_id, []).append(extra)
    rule_services = set(
        await db.scalars(
            select(PriceRule.service_id).where(
                PriceRule.business_id == business.id, PriceRule.is_active
            )
        )
    )
    # Off, the page shows no reviews or stars.
    visible = (
        (Review.business_id == business.id)
        & Review.hidden.is_(False)
        & literal(business.show_reviews)
    )
    average, count = (
        await db.execute(select(func.avg(Review.rating), func.count(Review.id)).where(visible))
    ).one()
    latest = (
        await db.execute(
            select(Review, Customer.full_name)
            .join(Customer, Customer.id == Review.customer_id)
            .where(visible)
            .order_by(Review.pinned.desc(), Review.created_at.desc())
            .limit(10)
        )
    ).all()
    own_prices = await resource_prices(db, [service.id for service in services])
    # Professionals on time off of a day or more right now, until when.
    at_now = now()
    away: dict[int, date] = {}
    tz = ZoneInfo(business.timezone)
    for resource_id, off_ends in await db.execute(
        select(TimeOff.resource_id, TimeOff.ends_at).where(
            TimeOff.resource_id.in_(
                {resource.id for service in services for resource in service.resources}
            ),
            TimeOff.starts_at <= at_now,
            TimeOff.ends_at > at_now,
            TimeOff.ends_at - TimeOff.starts_at >= timedelta(hours=20),
        )
    ):
        last = (off_ends - timedelta(seconds=1)).astimezone(tz).date()
        away[resource_id] = max(away.get(resource_id, last), last)
    # Each professional's visible reviews, when the page shows reviews.
    pro_stars: dict[int, tuple[float | None, int]] = {}
    if business.show_reviews:
        for resource_id, average, count in await db.execute(
            select(Booking.resource_id, func.avg(Review.rating), func.count(Review.id))
            .join(Booking, Booking.id == Review.booking_id)
            .where(Review.business_id == business.id, Review.hidden.is_(False))
            .group_by(Booking.resource_id)
        ):
            pro_stars[resource_id] = (round(float(average), 2), count)
    giving = {
        resource.id for service in services for resource in service.resources if resource.is_active
    }
    hours = await db.scalars(
        select(WorkingHours)
        .where(WorkingHours.resource_id.in_(giving))
        .order_by(WorkingHours.weekday, WorkingHours.starts)
    )
    products = await db.scalars(
        select(Product)
        .where(Product.business_id == business.id, Product.is_active, Product.online)
        .order_by(Product.category, Product.name)
        .limit(40)
    )
    return PublicBusinessRead(
        products=[
            PublicProduct(id=p.id, name=p.name, price_minor=p.price_minor, category=p.category)
            for p in products
            if p.stock is None or p.stock > 0
        ],
        opening_hours=opening_hours(list(hours)),
        loyalty_visits=business.loyalty_visits,
        loyalty_reward=business.loyalty_reward,
        allow_full_payment=business.allow_full_payment,
        booking_policy=business.booking_policy,
        announcement=business.announcement,
        online_paused=business.online_paused,
        online_paused_until=business.online_paused_until,
        brand_color=business.brand_color,
        faq=[FaqItem.model_validate(item) for item in business.faq],
        website=business.website,
        amenities=business.amenities,
        posts=[PostItem.model_validate(post) for post in business.posts],
        shortcuts=[ShortcutItem.model_validate(item) for item in business.shortcuts],
        zones=[ZoneItem.model_validate(zone) for zone in business.zones],
        gift_card_amounts=business.gift_card_amounts,
        sell_packages=business.sell_packages,
        queue_enabled=business.queue_enabled,
        early_percent=business.early_percent,
        early_days=business.early_days,
        open_matches=business.open_matches,
        walk_in_weekdays=business.walk_in_weekdays,
        late_cancel_hours=business.late_cancel_hours,
        late_cancel_fee_minor=business.late_cancel_fee_minor,
        no_show_fee_minor=business.no_show_fee_minor,
        has_plans=await db.scalar(
            select(MembershipPlan.id)
            .where(
                MembershipPlan.business_id == business.id,
                MembershipPlan.online.is_(True),
                MembershipPlan.is_active.is_(True),
            )
            .limit(1)
        )
        is not None,
        facebook=business.facebook,
        tiktok=business.tiktok,
        accepted_methods=list(business.accepted_methods),
        privacy_policy=business.privacy_policy,
        cover_url=business.cover_url,
        door_check_in=business.door_check_in,
        cancel_reasons=list(business.cancel_reasons),
        needs_code=bool(business.booking_code),
        ask_insurance=business.ask_insurance,
        ask_document=business.ask_document,
        hide_resource_choice=business.hide_resource_choice,
        full_payment_discount_percent=business.full_payment_discount_percent
        if business.allow_full_payment
        else 0,
        late_tolerance_minutes=business.late_tolerance_minutes,
        ask_invoice=business.ask_invoice,
        ask_emergency=business.ask_emergency,
        referral_percent=business.referral_percent,
        transfer_info=business.transfer_info,
        success_message=business.success_message,
        show_team=business.show_team,
        tax_percent=business.tax_percent,
        packages=await _public_packages(db, business)
        if business.show_packages or business.sell_packages
        else [],
        attended_count=await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.business_id == business.id, Booking.status == BookingStatus.COMPLETED
            )
        )
        if business.show_count
        else None,
        birthday_percent=business.birthday_percent,
        first_visit_percent=business.first_visit_percent,
        promos=[
            PublicPromo(
                code=coupon.code,
                kind=coupon.kind,
                value=coupon.value,
                valid_until=coupon.valid_until,
                valid_from=coupon.valid_from,
                min_price_minor=coupon.min_price_minor,
            )
            for coupon in await db.scalars(
                select(Coupon)
                .where(
                    Coupon.business_id == business.id,
                    Coupon.public,
                    Coupon.is_active,
                    or_(
                        Coupon.valid_until.is_(None),
                        Coupon.valid_until >= now().astimezone(ZoneInfo(business.timezone)).date(),
                    ),
                    or_(Coupon.max_uses.is_(None), Coupon.uses < Coupon.max_uses),
                )
                .order_by(Coupon.id)
                .limit(5)
            )
        ],
        cancel_reason_required=business.cancel_reason_required,
        gallery=list(business.gallery),
        no_slots_message=business.no_slots_message,
        last_minute_hours=business.last_minute_hours if business.last_minute_percent else 0,
        last_minute_percent=business.last_minute_percent if business.last_minute_hours else 0,
        require_email=business.require_email,
        ask_birthday=business.ask_birthday,
        ask_heard_from=business.ask_heard_from,
        away_message=business.away_message,
        locations=[
            LocationRead.model_validate(loc)
            for loc in await db.scalars(
                select(Location)
                .where(Location.business_id == business.id, Location.is_active)
                .order_by(Location.sort_order, Location.id)
            )
        ],
        points_per_thousand=business.points_per_thousand,
        point_value_minor=business.point_value_minor,
        customer_portal=business.customer_portal,
        finder=finder_for(business, [s.id for s in services]),
        delay_minutes=delay_today(business, now()),
        ask_nps=business.ask_nps,
        closures=[
            PublicClosureRead.model_validate(closure)
            for closure in await db.scalars(
                select(Closure)
                .where(
                    Closure.business_id == business.id,
                    Closure.ends_at > now(),
                    Closure.starts_at < now() + timedelta(days=60),
                )
                .order_by(Closure.starts_at)
                .limit(5)
            )
        ],
        name=business.name,
        slug=business.slug,
        description=business.description,
        address="" if business.hide_address else business.address,
        address_after_booking=business.hide_address and bool(business.address),
        phone=business.phone,
        whatsapp=business.whatsapp,
        instagram=business.instagram,
        requires_approval=business.requires_approval,
        timezone=business.timezone,
        currency=business.currency,
        max_days_ahead=business.max_days_ahead,
        cancel_until_hours=business.cancel_until_hours,
        rating_average=round(float(average), 2) if average is not None else None,
        rating_count=count,
        reviews=[
            PublicReviewRead(
                first_name=name.split()[0] if name.split() else "",
                rating=review.rating,
                comment=review.comment,
                created_at=review.created_at,
                reply=review.reply,
                replied_at=review.replied_at,
                pinned=review.pinned,
                praise=review.praise,
            )
            for review, name in latest
        ],
        services=[
            PublicServiceRead(
                id=service.id,
                name=service.name,
                description=service.description,
                duration_minutes=service.duration_minutes,
                buffer_minutes=service.buffer_minutes,
                price_minor=service.price_minor,
                deposit_minor=service.deposit_minor(),
                capacity=service.capacity,
                extras=[ExtraRead.model_validate(item) for item in extras.get(service.id, [])],
                has_price_rules=None in rule_services or service.id in rule_services,
                new_customers_only=service.new_customers_only,
                category=service.category,
                weekdays=list(service.weekdays),
                customer_note=service.customer_note,
                max_days_ahead=service.max_days_ahead,
                price_from=service.price_from,
                cancel_until_hours=service.cancel_until_hours,
                color=service.color,
                is_new=service.created_at >= now() - timedelta(days=30),
                popular=service.id == popular_id,
                was_price_minor=(
                    service.was_price_minor if service.was_price_minor > service.price_minor else 0
                ),
                returning_only=service.returning_only,
                online_meeting=bool(service.meeting_url),
                photo_url=service.photo_url,
                video_url=service.video_url,
                weekly_repeat_max=service.weekly_repeat_max,
                price_hidden=service.price_hidden,
                consent_text=service.consent_text,
                price_options=service.price_options,
                ask_photo=service.ask_photo,
                variants=[VariantItem.model_validate(item) for item in service.variants],
                request_only=service.request_only,
                group_discount_percent=service.group_discount_percent,
                members_only=service.members_only,
                prepare_text=service.prepare_text,
                deposit_non_refundable=service.deposit_non_refundable,
                includes=service.includes,
                keywords=service.keywords,
                unlisted=service.unlisted,
                max_seats=service.max_seats,
                starts_from=service.starts_from,
                starts_until=service.starts_until,
                arrive_early_minutes=service.arrive_early_minutes,
                featured=service.featured,
                min_seats=service.min_seats,
                only_tag=service.only_tag,
                requires_service_name=names.get(service.requires_service_id or 0, ""),
                price_note=service.price_note,
                badge=service.badge,
                once_per_customer=service.once_per_customer,
                hide_duration=service.hide_duration,
                at_home=service.at_home,
                requires_approval=service.requires_approval,
                deposit_first_visit_only=service.deposit_first_visit_only,
                note_hint=service.note_hint,
                note_required=service.note_required,
                asks_attendee=service.asks_attendee,
                max_per_week=service.max_per_week,
                available_from=service.available_from,
                available_until=service.available_until,
                questions=[Question.model_validate(item) for item in service.questions],
                resources=[
                    PublicResourceRead(
                        id=resource.id,
                        name=resource.name,
                        kind=resource.kind,
                        price_minor=own_prices.get((service.id, resource.id)),
                        bio=resource.bio,
                        specialties=resource.specialties,
                        photo_url=resource.photo_url,
                        away_until=away.get(resource.id),
                        rating_average=pro_stars.get(resource.id, (None, 0))[0],
                        rating_count=pro_stars.get(resource.id, (None, 0))[1],
                        instagram=resource.instagram,
                        languages=resource.languages,
                        portfolio=resource.portfolio,
                        location_id=resource.location_id,
                    )
                    for resource in sorted(service.resources, key=lambda item: item.id)
                    if resource.is_active and resource.online
                ],
            )
            for service in services
        ],
    )


@router.get("/businesses/{slug}/availability", responses=NOT_FOUND)
async def get_availability(
    slug: str,
    service_id: int,
    day: date,
    db: DbSession,
    resource_id: int | None = None,
    seats: Annotated[int, Query(ge=1, le=50)] = 1,
    extra_ids: Annotated[list[int], Query(max_length=10)] = [],  # noqa: B006
    variant: Annotated[int | None, Query(ge=0, le=5)] = None,
) -> AvailabilityRead:
    """Free start times for the service on `day` (the business's local date), with who is free
    at each; `resource_id` narrows it to one. For a group class, the times with `seats` left,
    and how many are left. Extras with minutes (`extra_ids`) need a longer free time. Each time
    says its price per person, which a price rule can change."""
    business = await _business(db, slug)
    # A service only the team books still lists its times, for a customer moving a booking.
    service = await bookable_service(db, business, service_id, online_only=False)
    return await _free_times(db, business, service, day, resource_id, seats, extra_ids, variant)


@router.get("/businesses/{slug}/next-free", responses=NOT_FOUND)
async def get_next_free(
    slug: str,
    service_id: int,
    db: DbSession,
    from_day: date | None = None,
    resource_id: int | None = None,
    seats: Annotated[int, Query(ge=1, le=50)] = 1,
    extra_ids: Annotated[list[int], Query(max_length=10)] = [],  # noqa: B006
    variant: Annotated[int | None, Query(ge=0, le=5)] = None,
) -> NextFreeRead:
    """The first day from `from_day` (today when left out) to the last one customers can book
    with a free time, and its times, as in availability; no day when none has one."""
    business = await _business(db, slug)
    service = await bookable_service(db, business, service_id, online_only=False)
    at = now()
    today = at.astimezone(ZoneInfo(business.timezone)).date()
    last = window(business, at, service).last_day
    day = max(from_day or today, today)
    while day <= last:
        found = await _free_times(
            db, business, service, day, resource_id, seats, extra_ids, variant
        )
        if found.slots:
            return NextFreeRead(date=day, slots=found.slots)
        day += timedelta(days=1)
    return NextFreeRead(date=None, slots=[])


@router.get("/businesses/{slug}/soonest", responses=NOT_FOUND)
async def get_soonest(slug: str, db: DbSession) -> list[SoonestRead]:
    """For each service customers book online, its first free time in the next two weeks (or
    up to the last day it can be booked), or none; the business page shows them on its cards."""
    business = await _business(db, slug)
    services = list(
        await db.scalars(
            select(Service)
            .where(Service.business_id == business.id, Service.is_active, Service.online)
            .options(selectinload(Service.resources))
            .order_by(Service.id)
        )
    )
    at = now()
    today = at.astimezone(ZoneInfo(business.timezone)).date()
    found: list[SoonestRead] = []
    for service in services[:30]:
        last = min(window(business, at, service).last_day, today + timedelta(days=13))
        day, first = today, None
        while day <= last and first is None:
            times = await _free_times(db, business, service, day, None, 1, [])
            first = times.slots[0].starts_at if times.slots else None
            day += timedelta(days=1)
        found.append(SoonestRead(service_id=service.id, starts_at=first))
    return found


@router.get("/businesses/{slug}/days", responses=NOT_FOUND)
async def get_free_days(
    slug: str,
    service_id: int,
    db: DbSession,
    from_day: date | None = None,
    days: Annotated[int, Query(ge=1, le=31)] = 14,
    resource_id: int | None = None,
    seats: Annotated[int, Query(ge=1, le=50)] = 1,
    extra_ids: Annotated[list[int], Query(max_length=10)] = [],  # noqa: B006
    variant: Annotated[int | None, Query(ge=0, le=5)] = None,
) -> FreeDaysRead:
    """How many free times each day has, from `from_day` (today when left out) for `days` days
    up to the last one customers can book, so the calendar can mark the full ones."""
    business = await _business(db, slug)
    service = await bookable_service(db, business, service_id, online_only=False)
    at = now()
    today = at.astimezone(ZoneInfo(business.timezone)).date()
    last = window(business, at, service).last_day
    day = max(from_day or today, today)
    counts: list[FreeDayRead] = []
    while day <= last and len(counts) < days:
        found = await _free_times(
            db, business, service, day, resource_id, seats, extra_ids, variant
        )
        counts.append(FreeDayRead(date=day, free=len(found.slots)))
        day += timedelta(days=1)
    return FreeDaysRead(days=counts)


async def _free_times(
    db: AsyncSession,
    business: Business,
    service: Service,
    day: date,
    resource_id: int | None,
    seats: int,
    extra_ids: list[int],
    variant: int | None = None,
) -> AvailabilityRead:
    """The service's free times on `day`, with who is free and the price of each."""
    ids = active_resource_ids(service, resource_id)
    chosen = await chosen_extras(db, service, extra_ids)
    version = virtual_extras(business, service, variant)
    added = sum(extra.minutes for extra in chosen + version)
    if await day_is_full(db, business, service, day):
        return AvailabilityRead(date=day, slots=[])
    slots = await class_slots(
        db, business, service, day, ids, now(), seats=seats, extra_minutes=added
    )
    length = timedelta(minutes=service.duration_minutes + added)
    rules = await rules_for(db, business, service)
    base = await base_price(db, service, resource_id) + sum(v.price_minor for v in version)
    read: list[SlotRead] = []
    for start, free in slots.items():
        rule = rule_at(rules, business, start)
        read.append(
            SlotRead(
                starts_at=start,
                ends_at=start + length,
                resource_ids=[resource for resource, _ in free],
                seats_left=max(left for _, left in free) if service.capacity > 1 else None,
                price_minor=base + adjustment(base, rule),
                rule_name=rule.name if rule else "",
            )
        )
    return AvailabilityRead(date=day, slots=read)


@router.post(
    "/businesses/{slug}/bookings",
    status_code=status.HTTP_201_CREATED,
    responses={
        403: {
            "model": ErrorRead,
            "description": "customer_blocked: the business blocked them; too_many_no_shows: "
            "the business doesn't take online bookings after that many no-shows; "
            "new_customers_only: the service is only for a first visit; returning_only: only "
            "for customers who already came",
        },
        409: {
            "model": ErrorRead,
            "description": "slot_taken: someone booked it just before; day_full: the service "
            "takes no more bookings that day; day_not_offered: not offered that weekday; "
            "too_many_bookings: the customer already has the most upcoming bookings the "
            "business allows; online_paused: the business stopped online bookings for now; "
            "month_limit: the customer has the most online bookings that month the business "
            "allows; too_soon: the service needs more days since their last one",
        },
        404: {"model": ErrorRead},
        422: {
            "model": ErrorRead,
            "description": "slot_unavailable: not a free time; email_required: the business "
            "needs an email; address_required: the service is at the customer's place; "
            "document_required: the business needs an ID number; too_many_seats: more people "
            "than one booking of the service takes",
        },
        502: {"model": ErrorRead, "description": "payment_unavailable"},
    },
)
async def create_booking(
    slug: str,
    body: PublicBookingCreate,
    db: DbSession,
    settings: AppSettings,
    payments: Payments,
    request: Request,
) -> PublicBookingCreated:
    """Book a free time. Without a deposit the booking is confirmed; with one it holds the time
    for the business's hold minutes and `checkout_url` is where to pay it."""
    _guard(request, settings, body.website)
    at = now()
    business = await _business(db, slug)
    refresh_pause(business, at)
    if business.online_paused:
        raise HTTPException(status.HTTP_409_CONFLICT, "online_paused")
    service = await bookable_service(db, business, body.service_id)
    await expire_holds(db, at)
    if body.seats > 1 and service.capacity <= 1:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "one_seat")
    if body.use_package and body.seats > 1:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "package_one_seat")
    if body.pay_in_full and not business.allow_full_payment:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "full_payment_off")
    if business.booking_policy and not body.accept_policy:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "policy_not_accepted")
    if business.require_email and not body.customer.email:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "email_required")
    if service.at_home and not body.address:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "address_required")
    if service.note_required and not body.note:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "note_required")
    if business.ask_document and not body.document:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "document_required")
    if service.max_seats and body.seats > service.max_seats:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "too_many_seats")
    if business.booking_code and body.access_code.upper() != business.booking_code.upper():
        raise HTTPException(status.HTTP_403_FORBIDDEN, "code_required")
    if service.consent_text and not body.accept_consent:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "consent_required")
    if service.request_only:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "request_only")
    if service.at_home and business.zones and not body.zone:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "zone_required")
    if service.variants and body.variant is None:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "variant_required")
    if body.repeat_weeks > service.weekly_repeat_max:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "too_many_weeks")
    chosen = await chosen_extras(db, service, body.extra_ids) + virtual_extras(
        business,
        service,
        body.variant,
        body.zone if service.at_home else "",
        body.price_option,
    )
    pricing = await price_at(
        db, business, service, body.starts_at, chosen, body.resource_id, online_at=at
    )
    pricing.adjustment_minor -= group_discount(service, pricing.per_person_minor, body.seats)
    picks = await picked_products(db, business, body.products)
    customer = await customer_for(db, business, body.customer)
    pricing.extras = [*pricing.extras, *await own_terms(db, service, customer)]
    if business.block_with_debt and await unpaid_charges(db, customer.id):
        raise HTTPException(status.HTTP_403_FORBIDDEN, "unpaid_charges")
    is_new = not await came_before(db, customer)
    if (
        is_new
        and business.new_customer_notice_hours
        and body.starts_at - at < timedelta(hours=business.new_customer_notice_hours)
    ):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "too_soon_for_new")
    if (
        is_new
        and business.new_customers_daily
        and await new_customers_on(db, business, body.starts_at) >= business.new_customers_daily
    ):
        raise HTTPException(status.HTTP_409_CONFLICT, "new_customers_full")
    if service.only_tag and service.only_tag not in customer.tags:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "members_only")
    if service.members_only and (
        await active_membership(db, customer.id, local_day(business, body.starts_at)) is None
    ):
        raise HTTPException(status.HTTP_403_FORBIDDEN, "plan_only")
    link = await _one_time_link(db, business, body.link_code, service)
    await check_service_caps(db, service, customer, at)
    if service.requires_service_id and not await db.scalar(
        select(Booking.id)
        .where(
            Booking.customer_id == customer.id,
            Booking.service_id == service.requires_service_id,
            Booking.status == BookingStatus.COMPLETED,
        )
        .limit(1)
    ):
        raise HTTPException(status.HTTP_403_FORBIDDEN, "needs_previous")
    asked = None if business.hide_resource_choice else body.resource_id
    resource_id = None
    if asked is None and customer.preferred_resource_id:
        # Their usual professional when free at that time; anyone free otherwise.
        try:
            resource_id = await pick_resource(
                db,
                business,
                service,
                body.starts_at,
                customer.preferred_resource_id,
                at,
                seats=body.seats,
                extra_minutes=pricing.extra_minutes,
            )
        except HTTPException:
            resource_id = None
    if resource_id is None:
        resource_id = await pick_resource(
            db,
            business,
            service,
            body.starts_at,
            asked,
            at,
            seats=body.seats,
            extra_minutes=pricing.extra_minutes,
        )
    referrer = await referrer_for(db, business, customer, body.referral_code)
    if customer.blocked:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "customer_blocked")
    rule = await no_show_rule_for(db, business, customer)
    if rule == NoShowRule.BLOCK:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "too_many_no_shows")
    await check_booking_limit(db, business, customer, at)
    await check_first_visit(db, service, customer)
    await check_daily_limit(db, business, service, body.starts_at)
    if business.one_per_day:
        await check_one_per_day(db, business, customer, body.starts_at)
    await check_online_caps(db, business, service, customer, body.starts_at)
    await check_days_between(db, service, customer, body.starts_at)
    answers = answers_for(service, body.answers)
    credits = Credits(
        coupon=await find_coupon(db, business, body.coupon_code, service, at)
        if body.coupon_code
        else None,
        package=await usable_package(db, customer, service, at) if body.use_package else None,
        gift_card=await find_gift_card(db, business, body.gift_card_code, at, service)
        if body.gift_card_code
        else None,
    )
    if body.use_package and credits.package is None:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "no_package")
    if credits.coupon is not None:
        await check_coupon_for(db, credits.coupon, customer)
        check_coupon_terms(
            credits.coupon, business, pricing.per_person_minor * body.seats, body.starts_at
        )
    booking, token, payment = await create_online_booking(
        db,
        settings,
        payments,
        business,
        service,
        resource_id,
        body.starts_at,
        customer,
        body.note,
        at,
        answers,
        credits,
        body.seats,
        pricing,
        pay_in_full=body.pay_in_full and not body.use_package,
        must_pay_deposit=rule == NoShowRule.DEPOSIT,
        came_before=not is_new,
        referral_percent=max(
            business.referral_percent
            if referrer and pricing.per_person_minor * body.seats >= business.referral_min_minor
            else 0,
            await birthday_percent_for(db, business, customer, body.starts_at),
            await first_visit_percent_for(db, business, customer),
            await member_percent_for(db, business, customer, body.starts_at),
            await tier_percent_for(db, business, customer),
        ),
        extra_deposit_percent=min(
            business.no_show_deposit_cap_percent,
            business.no_show_deposit_percent * await no_show_count(db, customer.id),
        )
        if business.no_show_deposit_percent
        else 0,
    )
    if link is not None:
        link.used_at = at
        link.booking_id = booking.id
    booking.access_need = body.access_need
    if referrer:
        customer.referred_by_id = referrer.id
    if business.booking_policy:
        booking.policy_accepted_at = at
    booking.customer_address = body.address if service.at_home else ""
    booking.heard_from = body.heard_from if business.ask_heard_from else ""
    booking.attendee_name = body.attendee_name if service.asks_attendee else ""
    booking.ref = body.ref.lower()
    booking.invoice_tax_id = body.invoice_tax_id if business.ask_invoice else ""
    if service.consent_text:
        booking.consent_at = at
    booking.zone = body.zone if service.at_home else ""
    booking.products = picks
    booking.attendee_phone = body.attendee_phone if body.attendee_name else ""
    booking.open_spots = body.open_spots if business.open_matches else 0
    booking.open_note = body.open_note if body.open_spots else ""
    if business.ask_insurance and body.insurance:
        customer.insurance = body.insurance
    if service.at_home and body.address:
        customer.address = body.address
    if business.ask_document:
        customer.document = body.document
    if business.ask_emergency and body.emergency_contact:
        customer.emergency_contact = body.emergency_contact
    if body.customer.birth_month and business.birthday_greeting:
        await schedule_birthday(db, business, customer, at)
    await booking_changed(db, settings, booking, None, at, token=token)
    await tell_team_new_booking(db, business, booking, at)
    repeated, skipped = await _repeat_weekly(
        db, settings, payments, business, service, booking, body, customer, at
    )
    await db.commit()
    view = await public_view(db, booking, at)
    return PublicBookingCreated(
        **view.model_dump(exclude={"checkout_url"}),
        checkout_url=payment.checkout_url if payment else None,
        manage_url=manage_url(settings, token),
        manage_token=token,
        repeated=repeated,
        skipped=skipped,
    )


async def _repeat_weekly(
    db: AsyncSession,
    settings: Settings,
    payments: PaymentProvider,
    business: Business,
    service: Service,
    first: Booking,
    body: PublicBookingCreate,
    customer: Customer,
    at: datetime,
) -> tuple[list[datetime], list[datetime]]:
    """The same time with the same professional for the weeks asked, each a booking of its own
    in one series; a week that isn't free is skipped. Only for a service without a deposit."""
    if body.repeat_weeks <= 0:
        return [], []
    if first.deposit_minor > 0:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "repeat_with_deposit")
    first.series_id = first.series_id or secrets.token_hex(8)
    chosen = await chosen_extras(db, service, body.extra_ids) + virtual_extras(
        business, service, body.variant, body.zone if service.at_home else "", body.price_option
    )
    repeated: list[datetime] = []
    skipped: list[datetime] = []
    for week in range(1, body.repeat_weeks + 1):
        starts = first.starts_at + timedelta(weeks=week)
        pricing = await price_at(
            db, business, service, starts, chosen, first.resource_id, online_at=at
        )
        try:
            resource_id = await pick_resource(
                db,
                business,
                service,
                starts,
                first.resource_id,
                at,
                seats=first.seats,
                extra_minutes=pricing.extra_minutes,
            )
            booking, token, _ = await create_online_booking(
                db,
                settings,
                payments,
                business,
                service,
                resource_id,
                starts,
                customer,
                body.note,
                at,
                list(first.answers),
                None,
                first.seats,
                pricing,
            )
        except HTTPException:
            skipped.append(starts)
            continue
        booking.series_id = first.series_id
        booking.zone = first.zone
        booking.consent_at = first.consent_at
        booking.policy_accepted_at = first.policy_accepted_at
        await booking_changed(db, settings, booking, None, at, token=token)
        repeated.append(starts)
    return repeated, skipped


async def picked_products(
    db: AsyncSession, business: Business, picks: list[ProductPick]
) -> list[dict[str, object]]:
    """The products asked for at the visit, with their names and prices now. 422
    invalid_product for one the business doesn't offer online."""
    if not picks:
        return []
    found = {
        product.id: product
        for product in await db.scalars(
            select(Product).where(
                Product.business_id == business.id,
                Product.id.in_([pick.id for pick in picks]),
                Product.is_active,
                Product.online,
            )
        )
    }
    chosen: list[dict[str, object]] = []
    for pick in picks:
        product = found.get(pick.id)
        if product is None or (product.stock is not None and product.stock < pick.quantity):
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_product")
        chosen.append(
            {
                "id": product.id,
                "name": product.name,
                "quantity": pick.quantity,
                "price_minor": product.price_minor,
            }
        )
    return chosen


async def _public_packages(db: DbSession, business: Business) -> list[PublicPackage]:
    """The active session packages, cheapest first, with the names of their services."""
    names = {
        service_id: name
        for service_id, name in await db.execute(
            select(Service.id, Service.name).where(
                Service.business_id == business.id, Service.is_active, Service.online
            )
        )
    }
    return [
        PublicPackage(
            id=package.id,
            name=package.name,
            sessions=package.sessions,
            price_minor=package.price_minor,
            valid_days=package.valid_days,
            service_names=[names[i] for i in package.service_ids if i in names],
        )
        for package in await db.scalars(
            select(Package)
            .where(Package.business_id == business.id, Package.is_active)
            .order_by(Package.price_minor, Package.id)
            .limit(10)
        )
    ]


async def check_service_caps(
    db: DbSession, service: Service, customer: Customer, at: datetime
) -> None:
    """409 service_once when the service is once per customer and they already have one of it
    (not cancelled or expired); 409 service_upcoming when they already have the most coming
    bookings of it the service allows."""
    if service.once_per_customer and await db.scalar(
        select(Booking.id)
        .where(
            Booking.customer_id == customer.id,
            Booking.service_id == service.id,
            Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
        )
        .limit(1)
    ):
        raise HTTPException(status.HTTP_409_CONFLICT, "service_once")
    if service.max_upcoming > 0:
        coming = await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.customer_id == customer.id,
                Booking.service_id == service.id,
                Booking.status.in_(ACTIVE_STATUSES),
                Booking.starts_at > at,
            )
        )
        if (coming or 0) >= service.max_upcoming:
            raise HTTPException(status.HTTP_409_CONFLICT, "service_upcoming")


async def first_visit_percent_for(db: DbSession, business: Business, customer: Customer) -> int:
    """The business's welcome percent when the customer has no other booking with it (not
    cancelled or expired); 0 otherwise."""
    if business.first_visit_percent <= 0:
        return 0
    other = await db.scalar(
        select(Booking.id)
        .where(
            Booking.customer_id == customer.id,
            Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
        )
        .limit(1)
    )
    return 0 if other else business.first_visit_percent


async def birthday_percent_for(
    db: DbSession, business: Business, customer: Customer, starts_at: datetime
) -> int:
    """The business's birthday percent when the booking falls in the customer's birthday month
    and it's their first booking that month (not cancelled or expired); 0 otherwise."""
    if business.birthday_percent <= 0 or not customer.birth_month:
        return 0
    local = starts_at.astimezone(ZoneInfo(business.timezone))
    if local.month != customer.birth_month:
        return 0
    first = local.date().replace(day=1)
    last = (first + timedelta(days=32)).replace(day=1)
    start, _ = day_bounds(first, ZoneInfo(business.timezone))
    end, _ = day_bounds(last, ZoneInfo(business.timezone))
    other = await db.scalar(
        select(Booking.id)
        .where(
            Booking.customer_id == customer.id,
            Booking.starts_at >= start,
            Booking.starts_at < end,
            Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
        )
        .limit(1)
    )
    return 0 if other else business.birthday_percent


async def referrer_for(
    db: DbSession, business: Business, customer: Customer, code: str
) -> Customer | None:
    """Who referred a customer booking for the first time with a friend's code, when the
    business gives referrals and the code is another customer's; None otherwise."""
    if not code or business.referral_percent <= 0 or customer.referred_by_id is not None:
        return None
    if await db.scalar(select(Booking.id).where(Booking.customer_id == customer.id).limit(1)):
        return None
    return await db.scalar(
        select(Customer)
        .where(
            Customer.business_id == business.id,
            func.upper(Customer.referral_code) == code.upper(),
            Customer.id != customer.id,
        )
        .limit(1)
    )


@router.post(
    "/businesses/{slug}/quote",
    responses={404: {"model": ErrorRead}, 422: {"model": ErrorRead}},
)
async def quote(slug: str, body: QuoteCreate, db: DbSession) -> QuoteRead:
    """The price, deposit and what's left to pay with extras, a coupon and a gift card, before
    booking; with `starts_at`, its price rule too. 422 invalid_coupon, invalid_gift_card or
    invalid_extra when one can't be used. Nothing is used up."""
    at = now()
    business = await _business(db, slug)
    service = await bookable_service(db, business, body.service_id)
    if body.resource_id is not None:
        active_resource_ids(service, body.resource_id)
    pricing = await price_at(
        db,
        business,
        service,
        body.starts_at,
        await chosen_extras(db, service, body.extra_ids)
        + virtual_extras(business, service, body.variant, body.zone, body.price_option),
        body.resource_id,
        online_at=at,
    )
    pricing.adjustment_minor -= group_discount(service, pricing.per_person_minor, body.seats)
    coupon = (
        await find_coupon(db, business, body.coupon_code, service, at) if body.coupon_code else None
    )
    card = (
        await find_gift_card(db, business, body.gift_card_code, at, service)
        if body.gift_card_code
        else None
    )
    if body.pay_in_full and not business.allow_full_payment:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "full_payment_off")
    full_price = pricing.per_person_minor * body.seats
    if coupon is not None:
        check_coupon_terms(coupon, business, full_price, body.starts_at)
    discount = coupon.discount(full_price) if coupon else 0
    if body.pay_in_full:
        discount += full_payment_discount(business, full_price - discount)
    price = full_price - discount
    deposit = price if body.pay_in_full else service.deposit_minor(price, body.seats)
    from_card = min(card.balance_minor, deposit) if card else 0
    quoted = QuoteRead(
        price_minor=price,
        discount_minor=discount,
        deposit_minor=deposit,
        gift_card_minor=from_card,
        to_pay_minor=deposit - from_card,
        gift_card_balance_minor=card.balance_minor if card else None,
        extras_minor=pricing.extras_minor * body.seats,
        adjustment_minor=pricing.adjustment_minor * body.seats,
        rule_name=pricing.rule.name if pricing.rule else "",
        last_minute=pricing.last_minute,
        extra_minutes=pricing.extra_minutes,
    )
    await db.rollback()
    return quoted


@router.get("/bookings/{token}", responses=NOT_FOUND)
async def get_my_booking(token: str, db: DbSession) -> PublicBookingRead:
    """The booking behind a customer's private link."""
    at = now()
    await expire_holds(db, at)
    await db.commit()
    return await public_view(db, await _booking(db, token), at)


async def _check_can_change(
    db: DbSession, business: Business, booking: Booking, at: datetime
) -> None:
    if booking.status not in ACTIVE_STATUSES:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    service = await db.get_one(Service, booking.service_id)
    if not can_change(business, booking, service, at):
        raise HTTPException(status.HTTP_409_CONFLICT, "too_late")


CHANGE_ERRORS: dict[int | str, dict[str, object]] = {
    404: {"model": ErrorRead},
    409: {
        "model": ErrorRead,
        "description": "not_active, too_late (past the business's limit), slot_taken or "
        "too_many_moves (moved as many times as the business allows)",
    },
    422: {"model": ErrorRead, "description": "slot_unavailable"},
}


async def _one_time_link(
    db: AsyncSession, business: Business, code: str, service: Service
) -> OneTimeLink | None:
    """The business's link that works once, by its code: 404 link_not_found, 409 link_used,
    422 link_other_service when it's for another service."""
    if not code:
        return None
    link = await db.scalar(
        select(OneTimeLink)
        .where(OneTimeLink.business_id == business.id, OneTimeLink.code == code.upper())
        .with_for_update()
    )
    if link is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "link_not_found")
    if link.used_at is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "link_used")
    if link.service_id is not None and link.service_id != service.id:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "link_other_service")
    return link


@router.post("/bookings/{token}/cancel", responses=CHANGE_ERRORS)
async def cancel_my_booking(
    token: str, db: DbSession, settings: AppSettings, body: CancelBody | None = None
) -> PublicBookingRead:
    """Cancel up to the limit before the start (the service's own, or the business's), with a
    reason if the customer wants to give one (422 reason_required where the business asks for
    it). A paid deposit is marked to give back."""
    at = now()
    await expire_holds(db, at)
    booking = await _booking(db, token)
    business = await db.get_one(Business, booking.business_id)
    await _check_can_change(db, business, booking, at)
    if business.cancel_reason_required and not (body and body.reason):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "reason_required")
    before = booking.status
    booking.status = BookingStatus.CANCELLED
    booking.cancelled_by = CancelledBy.CUSTOMER
    booking.cancel_reason = body.reason if body else ""
    booking.hold_expires_at = None
    service = await db.get_one(Service, booking.service_id)
    booking.refund_due = booking.deposit_paid and refund_on_cancel(business, booking, at, service)
    if booking.refund_due and business.refund_as_credit:
        # The deposit stays as their credit for the next booking instead of going back.
        customer = await db.get_one(Customer, booking.customer_id)
        customer.credit_minor += booking.deposit_minor
        booking.refund_due = False
    await booking_changed(db, settings, booking, before, at, by_customer=True)
    await db.commit()
    return await public_view(db, booking, at)


@router.post("/bookings/{token}/move", responses=CHANGE_ERRORS)
async def move_my_booking(
    token: str, body: BookingMove, db: DbSession, settings: AppSettings
) -> PublicBookingRead:
    """Move to another free time, up to the business's limit before the current start. The
    deposit, paid or pending, stays with the booking."""
    at = now()
    await expire_holds(db, at)
    booking = await _booking(db, token)
    business = await db.get_one(Business, booking.business_id)
    await _check_can_change(db, business, booking, at)
    if business.max_moves and booking.move_count >= business.max_moves:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_moves")
    service = await bookable_service(db, business, booking.service_id, online_only=False)
    resource_id = await pick_resource(
        db,
        business,
        service,
        body.starts_at,
        body.resource_id,
        at,
        except_booking=booking.id,
        seats=booking.seats,
        extra_minutes=booking.extra_minutes,
    )
    starts_at = body.starts_at.astimezone(UTC)
    moved_from = booking.starts_at
    await check_daily_limit(db, business, service, starts_at, except_booking=booking.id)
    booking.class_key = await take_seats(
        db, service, resource_id, starts_at, booking.seats, at, except_booking=booking.id
    )
    booking.resource_id = resource_id
    booking.starts_at = starts_at
    # The price stays as booked; only the time changes.
    booking.ends_at = starts_at + timedelta(
        minutes=service.duration_minutes + booking.extra_minutes
    )
    booking.blocked_until = booking.ends_at + timedelta(minutes=service.buffer_minutes)
    await save_booking(db)
    if moved_from != starts_at:
        booking.move_count += 1
        await booking_changed(
            db, settings, booking, booking.status, at, token=token, moved_from=moved_from
        )
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/bookings/{token}/proposal",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def answer_proposal(
    token: str, body: ProposalAnswer, db: DbSession, settings: AppSettings
) -> PublicBookingRead:
    """Accept the time the business proposed (the booking moves there, the same length) or
    decline it (it stays). 409 no_proposal; 409 slot_taken when the time was taken since."""
    at = now()
    booking = await _booking(db, token)
    if booking.proposed_starts_at is None or booking.status not in ACTIVE_STATUSES:
        raise HTTPException(status.HTTP_409_CONFLICT, "no_proposal")
    proposed = booking.proposed_starts_at
    booking.proposed_starts_at = None
    if body.accept and proposed > at:
        service = await db.get_one(Service, booking.service_id)
        length = booking.ends_at - booking.starts_at
        extra = booking.blocked_until - booking.ends_at
        moved_from = booking.starts_at
        booking.class_key = await take_seats(
            db, service, booking.resource_id, proposed, booking.seats, at, except_booking=booking.id
        )
        booking.starts_at = proposed
        booking.ends_at = proposed + length
        booking.blocked_until = booking.ends_at + extra
        await save_booking(db)
        await booking_changed(
            db, settings, booking, booking.status, at, token=token, moved_from=moved_from
        )
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/bookings/{token}/attend",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead, "description": "not_active"}},
)
async def confirm_attendance(token: str, db: DbSession) -> PublicBookingRead:
    """The customer says they're coming; the business sees it in its agenda."""
    at = now()
    await expire_holds(db, at)
    booking = await _booking(db, token)
    if booking.status not in ACTIVE_STATUSES:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    if booking.attendance_confirmed_at is None:
        booking.attendance_confirmed_at = at
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/bookings/{token}/note",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead, "description": "too_late"}},
)
async def change_my_note(token: str, body: NoteChange, db: DbSession) -> PublicBookingRead:
    """The customer changes the note for the business, while they can still change the booking.
    A required note can't be emptied (422 note_required)."""
    at = now()
    booking = await _booking(db, token)
    business = await db.get_one(Business, booking.business_id)
    await _check_can_change(db, business, booking, at)
    service = await db.get_one(Service, booking.service_id)
    if service.note_required and not body.note:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "note_required")
    booking.note = body.note
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/bookings/{token}/late",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead, "description": "not_now"}},
)
async def running_late(token: str, body: RunningLate, db: DbSession) -> PublicBookingRead:
    """The customer says they're running late, from 2 hours before their time until it ends;
    the team sees it on the agenda."""
    at = now()
    booking = await _booking(db, token)
    if booking.status != BookingStatus.CONFIRMED:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    if not booking.starts_at - timedelta(hours=2) <= at <= booking.ends_at:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_now")
    booking.late_minutes = body.minutes
    booking.late_at = at
    await db.commit()
    return await public_view(db, booking, at)


@router.post("/bookings/{token}/messages", responses=NOT_FOUND)
async def choose_messages(token: str, body: MessagesChoice, db: DbSession) -> PublicBookingRead:
    """The customer stops (or starts again) getting messages from the business: reminders,
    promotions and greetings stay in the outbox, not sent."""
    at = now()
    booking = await _booking(db, token)
    customer = await db.get_one(Customer, booking.customer_id)
    customer.no_messages = body.off
    if body.off:
        customer.accepts_marketing = False
        await db.execute(
            update(Notification)
            .where(
                Notification.customer_id == customer.id,
                Notification.send_at > at,
                Notification.cancelled.is_(False),
            )
            .values(muted=True)
        )
    await db.commit()
    return await public_view(db, booking, at)


@router.get("/bookings/{token}/others", responses=NOT_FOUND)
async def my_other_bookings(token: str, db: DbSession) -> list[OtherBookingRead]:
    """The customer's other upcoming bookings at the same business, soonest first, 10 at most."""
    at = now()
    booking = await _booking(db, token)
    rows = await db.execute(
        select(Booking, Service.name, Resource.name)
        .join(Service, Service.id == Booking.service_id)
        .join(Resource, Resource.id == Booking.resource_id)
        .where(
            Booking.customer_id == booking.customer_id,
            Booking.id != booking.id,
            Booking.starts_at > at,
            Booking.status.in_(ACTIVE_STATUSES),
        )
        .order_by(Booking.starts_at)
        .limit(10)
    )
    return [
        OtherBookingRead(
            service_name=service_name,
            resource_name=resource_name,
            starts_at=other.starts_at,
            status=other.status,
            code=other.code,
        )
        for other, service_name, resource_name in rows.all()
    ]


# How early before its time a customer can say they're there.
ARRIVE_EARLY = timedelta(minutes=30)


@router.post(
    "/bookings/{token}/arrive",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead, "description": "not_now"}},
)
async def arrive(token: str, db: DbSession) -> PublicBookingRead:
    """The customer says they're at the business, from half an hour before their time until it
    ends; the team sees it on the agenda."""
    at = now()
    await expire_holds(db, at)
    booking = await _booking(db, token)
    if booking.status != BookingStatus.CONFIRMED:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    if not booking.starts_at - ARRIVE_EARLY <= at <= booking.ends_at:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_now")
    if booking.arrived_at is None:
        booking.arrived_at = at
        if booking.attendance_confirmed_at is None:
            booking.attendance_confirmed_at = at
        await tell_team_arrived(db, await db.get_one(Business, booking.business_id), booking)
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/businesses/{slug}/check-in",
    responses={
        404: {"model": ErrorRead, "description": "not_found, or no_booking_now for that phone"},
        429: {"model": ErrorRead},
    },
)
async def check_in(
    slug: str, body: CheckIn, db: DbSession, settings: AppSettings, request: Request
) -> CheckedIn:
    """A customer at the door types their phone (or their booking's code, or scans its QR): their
    confirmed booking from half an hour
    before its time until it ends is marked arrived, for the team's agenda. Only for a business
    that turned on the screen at the door. It answers with the first name and the booking, so a
    wrong number shows nobody else's details beyond a first name."""
    _guard(request, settings, body.website)
    at = now()
    business = await _business(db, slug)
    if not business.door_check_in:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    customer = None
    booking = None
    now_and_confirmed = (
        Booking.business_id == business.id,
        Booking.status == BookingStatus.CONFIRMED,
        Booking.starts_at <= at + ARRIVE_EARLY,
        Booking.ends_at >= at,
    )
    if body.code:
        booking = await db.scalar(
            select(Booking)
            .where(Booking.code == body.code.upper(), *now_and_confirmed)
            .order_by(Booking.starts_at)
            .limit(1)
        )
        if booking is not None:
            customer = await db.get_one(Customer, booking.customer_id)
    elif body.phone:
        customer = await db.scalar(
            select(Customer).where(
                Customer.business_id == business.id, Customer.phone == body.phone
            )
        )
        if customer is not None:
            booking = await db.scalar(
                select(Booking)
                .where(Booking.customer_id == customer.id, *now_and_confirmed)
                .order_by(Booking.starts_at)
                .limit(1)
            )
    if customer is None or booking is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "no_booking_now")
    if booking.arrived_at is None:
        booking.arrived_at = at
        if booking.attendance_confirmed_at is None:
            booking.attendance_confirmed_at = at
        await tell_team_arrived(db, business, booking)
    service = await db.get_one(Service, booking.service_id)
    resource = await db.get_one(Resource, booking.resource_id)
    await db.commit()
    return CheckedIn(
        first_name=customer.full_name.split()[0] if customer.full_name.split() else "",
        starts_at=booking.starts_at,
        service_name=service.name,
        resource_name=resource.name,
    )


@router.post(
    "/businesses/{slug}/waitlist",
    status_code=status.HTTP_201_CREATED,
    responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}},
)
async def join_waitlist(
    slug: str, body: WaitlistCreate, db: DbSession, settings: AppSettings, request: Request
) -> WaitlistJoined:
    """Wait for a time on a day with none free; the customer hears as soon as one frees up.
    Asking twice for the same service and day counts once."""
    _guard(request, settings, "")
    business = await _business(db, slug)
    service = await bookable_service(db, business, body.service_id)
    customer = await customer_for(db, business, body.customer)
    if customer.blocked:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "customer_blocked")
    entry = await db.scalar(
        select(WaitlistEntry).where(
            WaitlistEntry.service_id == service.id,
            WaitlistEntry.customer_id == customer.id,
            WaitlistEntry.day == body.day,
        )
    )
    if entry is None:
        entry = WaitlistEntry(
            business_id=business.id,
            service_id=service.id,
            customer_id=customer.id,
            day=body.day,
            part_of_day=body.part_of_day,
        )
        db.add(entry)
    else:
        # Asking again means they still want to hear.
        entry.notified_at = None
    if body.resource_id is not None and any(r.id == body.resource_id for r in service.resources):
        entry.resource_id = body.resource_id
    if body.from_hour is not None or body.until_hour is not None:
        entry.from_hour = body.from_hour
        entry.until_hour = body.until_hour
        if (
            body.from_hour is not None
            and body.until_hour is not None
            and body.until_hour <= body.from_hour
        ):
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_hours")
        entry.part_of_day = body.part_of_day
    await db.commit()
    return WaitlistJoined(service_name=service.name, day=body.day)


@router.post("/bookings/{token}/points", responses=NOT_FOUND)
async def redeem_my_points(token: str, body: PointsRedeem, db: DbSession) -> PublicBookingRead:
    """The customer turns their points into credit for their bookings. 409 points_off or
    not_enough_points."""
    from app.api.growth import redeem

    booking = await _booking(db, token)
    business = await db.get_one(Business, booking.business_id)
    customer = await db.get_one(Customer, booking.customer_id)
    await redeem(db, business, customer, body.points)
    await db.commit()
    return await public_view(db, booking, now())


@router.post(
    "/bookings/{token}/review",
    status_code=status.HTTP_201_CREATED,
    responses={
        404: {"model": ErrorRead},
        409: {"model": ErrorRead, "description": "not_completed or already_reviewed"},
    },
)
async def review_my_booking(token: str, body: ReviewCreate, db: DbSession) -> PublicBookingRead:
    """Rate a booking the customer came to, once."""
    at = now()
    booking = await _booking(db, token)
    if booking.status != BookingStatus.COMPLETED:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_completed")
    if await db.scalar(select(Review.id).where(Review.booking_id == booking.id)):
        raise HTTPException(status.HTTP_409_CONFLICT, "already_reviewed")
    db.add(
        Review(
            business_id=booking.business_id,
            booking_id=booking.id,
            customer_id=booking.customer_id,
            rating=body.rating,
            comment=body.comment,
            praise=list(dict.fromkeys(body.praise)),
            nps=body.nps,
        )
    )
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/bookings/{token}/pay",
    responses={
        404: {"model": ErrorRead},
        409: {"model": ErrorRead, "description": "not_pending: nothing to pay"},
        502: {"model": ErrorRead},
    },
)
async def pay_my_booking(
    token: str, db: DbSession, settings: AppSettings, payments: Payments
) -> PublicBookingRead:
    """A new checkout for a pending deposit, e.g. after a rejected card."""
    at = now()
    await expire_holds(db, at)
    booking = await _booking(db, token)
    if (
        booking.status != BookingStatus.PENDING_DEPOSIT
        or booking.deposit_paid
        or booking.hold_expires_at is None
        or booking.hold_expires_at <= at
    ):
        raise HTTPException(status.HTTP_409_CONFLICT, "not_pending")
    business = await db.get_one(Business, booking.business_id)
    service = await db.get_one(Service, booking.service_id)
    await start_checkout(db, settings, payments, business, booking, service.name, token)
    await db.commit()
    return await public_view(db, booking, at)


@router.post(
    "/bookings/{token}/pay-rest",
    responses={
        404: {"model": ErrorRead},
        409: {"model": ErrorRead, "description": "nothing_due: nothing left to pay online"},
        502: {"model": ErrorRead},
    },
)
async def pay_rest_of_my_booking(
    token: str, db: DbSession, settings: AppSettings, payments: Payments
) -> PublicBookingRead:
    """A checkout for what's left to pay after the deposit, where the business takes whole
    payments online; `rest_checkout_url` is where to pay it."""
    at = now()
    await expire_holds(db, at)
    booking = await _booking(db, token)
    business = await db.get_one(Business, booking.business_id)
    due = await rest_due(db, booking)
    if not can_pay_rest(business, booking, due, at):
        raise HTTPException(status.HTTP_409_CONFLICT, "nothing_due")
    service = await db.get_one(Service, booking.service_id)
    await start_rest_checkout(db, settings, payments, business, booking, service.name, token, due)
    await db.commit()
    return await public_view(db, booking, at)


@router.get("/bookings/{token}/receipt", responses=NOT_FOUND)
async def my_booking_receipt(token: str, db: DbSession) -> ReceiptRead:
    """The booking's receipt: the price line by line, what was paid online and what's left to
    pay at the business."""
    return await receipt(db, await _booking(db, token), now())


@router.get("/bookings/{token}/calendar.ics", responses=NOT_FOUND)
async def my_booking_calendar(token: str, db: DbSession) -> Response:
    """The booking as a calendar file, to add it to the customer's calendar."""
    booking = await _booking(db, token)
    business = await db.get_one(Business, booking.business_id)
    service = await db.get_one(Service, booking.service_id)
    event = [
        f"UID:booking-{booking.id}@turnos",
        f"DTSTAMP:{ics.stamp(now())}",
        f"DTSTART:{ics.stamp(booking.starts_at)}",
        f"DTEND:{ics.stamp(booking.ends_at)}",
        f"SUMMARY:{ics.escape(f'{service.name} en {business.name}')}",
        f"STATUS:{'CANCELLED' if booking.status not in ACTIVE_STATUSES else 'CONFIRMED'}",
    ]
    if business.address:
        event.append(f"LOCATION:{ics.escape(business.address)}")
    return Response(
        ics.calendar(business.name, [event]),
        media_type="text/calendar; charset=utf-8",
        headers={"Content-Disposition": 'attachment; filename="turno.ics"'},
    )


@router.get("/bookings/{token}/qr.svg", responses=NOT_FOUND)
async def my_booking_qr(token: str, db: DbSession, settings: AppSettings) -> Response:
    """A QR of the business's door page with the booking's code, to scan when arriving."""
    booking = await _booking(db, token)
    business = await db.get_one(Business, booking.business_id)
    web = settings.public_web_url.rstrip("/")
    qr = segno.make(f"{web}/{business.slug}/llegue?codigo={booking.code}", error="m")
    return Response(
        qr.svg_inline(scale=6, border=2, dark="#1d1d1b", light="#ffffff"),
        media_type="image/svg+xml",
        headers={"Cache-Control": "private, max-age=3600"},
    )


@router.get("/businesses/{slug}/qr.svg", responses=NOT_FOUND)
async def business_qr(slug: str, db: DbSession, settings: AppSettings) -> Response:
    """A QR code of the business's booking page, to print or show at the counter."""
    business = await _business(db, slug)
    qr = segno.make(page_url(settings, business), error="m")
    return Response(
        qr.svg_inline(scale=8, border=2, dark="#1d1d1b", light="#ffffff"),
        media_type="image/svg+xml",
        headers={"Cache-Control": "public, max-age=3600"},
    )


@router.post(
    "/businesses/{slug}/gift-cards/check",
    responses={404: {"model": ErrorRead}, 429: {"model": ErrorRead}},
)
async def check_gift_card(
    slug: str, body: GiftCardCheck, request: Request, db: DbSession, settings: AppSettings
) -> GiftCardBalance:
    """What a gift card of the business has left, for whoever has its code. Tries count against
    the same limit as bookings, so codes can't be guessed one after another."""
    _guard(request, settings, "")
    business = await _business(db, slug)
    card = await db.scalar(
        select(GiftCard).where(
            GiftCard.business_id == business.id, GiftCard.code == normalize_code(body.code)
        )
    )
    if card is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "gift_card_not_found")
    today = now().astimezone(ZoneInfo(business.timezone)).date()
    return GiftCardBalance(
        balance_minor=card.balance_minor,
        amount_minor=card.amount_minor,
        currency=business.currency,
        expires_at=card.expires_at,
        recipient=card.recipient,
        message=card.message,
        usable=card.is_active
        and card.balance_minor > 0
        and (card.expires_at is None or card.expires_at >= today),
    )


@router.get("/businesses/{slug}/reviews", responses=NOT_FOUND)
async def public_reviews(
    slug: str,
    db: DbSession,
    offset: Annotated[int, Query(ge=0, le=100_000)] = 0,
    sort: Literal["newest", "best", "worst"] = "newest",
    stars: Annotated[int | None, Query(ge=1, le=5)] = None,
) -> PublicReviewsPage:
    """Every visible review of the business, 20 at a time: newest first (the pinned ones on top),
    or the best or the worst first; `stars` keeps those with that many. The average and the
    count are of all of them."""
    business = await _business(db, slug)
    visible = (
        (Review.business_id == business.id)
        & Review.hidden.is_(False)
        & literal(business.show_reviews)
    )
    average, count = (
        await db.execute(select(func.avg(Review.rating), func.count(Review.id)).where(visible))
    ).one()
    orders: dict[str, tuple[Any, ...]] = {
        "newest": (Review.pinned.desc(), Review.created_at.desc(), Review.id.desc()),
        "best": (Review.rating.desc(), Review.created_at.desc(), Review.id.desc()),
        "worst": (Review.rating.asc(), Review.created_at.desc(), Review.id.desc()),
    }
    shown = visible & (Review.rating == stars) if stars is not None else visible
    rows = (
        await db.execute(
            select(Review, Customer.full_name)
            .join(Customer, Customer.id == Review.customer_id)
            .where(shown)
            .order_by(*orders[sort])
            .offset(offset)
            .limit(21)
        )
    ).all()
    return PublicReviewsPage(
        rating_average=round(float(average), 2) if average is not None else None,
        rating_count=count,
        reviews=[
            PublicReviewRead(
                first_name=name.split()[0] if name.split() else "",
                rating=review.rating,
                comment=review.comment,
                created_at=review.created_at,
                reply=review.reply,
                replied_at=review.replied_at,
                pinned=review.pinned,
                praise=review.praise,
            )
            for review, name in rows[:20]
        ],
        next_offset=offset + 20 if len(rows) > 20 else None,
    )
