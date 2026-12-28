"""The booking page's membership plans (joining is a simulated payment), its busiest hours, each
professional's next free time, links that work once, and what the customer does from their
booking's link: say they're on the way, choose how the business writes to them and download
their data."""

from collections import Counter, defaultdict
from datetime import datetime, timedelta
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, Request, status
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.auth import AppSettings, DbSession
from app.bookings import active_resource_ids, customer_for, expire_holds, free_slots, now
from app.club import add_months, debt_of, local_day
from app.models import (
    ACTIVE_STATUSES,
    Booking,
    BookingStatus,
    Business,
    Customer,
    Membership,
    MembershipPlan,
    OneTimeLink,
    Resource,
    Service,
    StaffMessage,
)
from app.schemas import (
    ContactChoice,
    ErrorRead,
    MyData,
    NextFree,
    PlanJoin,
    PlanJoined,
    PopularHour,
    PublicBookingRead,
    PublicLink,
    PublicPlan,
)
from app.security import hash_token

router = APIRouter(prefix="/api/public", tags=["public"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}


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


@router.get("/businesses/{slug}/plans", responses=NOT_FOUND)
async def public_plans(slug: str, db: DbSession) -> list[PublicPlan]:
    """The monthly plans the business sells on its page."""
    business = await _business(db, slug)
    rows = await db.scalars(
        select(MembershipPlan)
        .where(
            MembershipPlan.business_id == business.id,
            MembershipPlan.online.is_(True),
            MembershipPlan.is_active.is_(True),
        )
        .order_by(MembershipPlan.price_minor, MembershipPlan.id)
    )
    return [
        PublicPlan(
            id=plan.id,
            name=plan.name,
            description=plan.description,
            price_minor=plan.price_minor,
            discount_percent=plan.discount_percent,
            included_per_month=plan.included_per_month,
            currency=business.currency,
        )
        for plan in rows
    ]


@router.post(
    "/businesses/{slug}/plans/{plan_id}/join",
    status_code=status.HTTP_201_CREATED,
    responses={**NOT_FOUND, 409: {"model": ErrorRead}},
)
async def join_plan(
    slug: str,
    plan_id: int,
    body: PlanJoin,
    db: DbSession,
    settings: AppSettings,
    request: Request,
) -> PlanJoined:
    """Join a plan from the page. The payment is simulated: nothing is charged, and the
    business sees the new member in its panel. 409 already_member."""
    from app.api.storefront import _guard

    _guard(request, settings, body.website)
    business = await _business(db, slug)
    plan = await db.scalar(
        select(MembershipPlan).where(
            MembershipPlan.id == plan_id,
            MembershipPlan.business_id == business.id,
            MembershipPlan.online.is_(True),
            MembershipPlan.is_active.is_(True),
        )
    )
    if plan is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "plan_not_found")
    customer = await customer_for(db, business, body.customer)
    if await db.scalar(
        select(Membership.id).where(
            Membership.customer_id == customer.id, Membership.ended_at.is_(None)
        )
    ):
        raise HTTPException(status.HTTP_409_CONFLICT, "already_member")
    start = local_day(business, now())
    membership = Membership(
        business_id=business.id,
        customer_id=customer.id,
        plan_id=plan.id,
        started_on=start,
        renews_on=add_months(start, 1),
    )
    db.add(membership)
    db.add(
        StaffMessage(
            business_id=business.id,
            kind="new_member",
            to=business.whatsapp or business.phone or business.name,
            body=f"Nuevo miembro: {customer.full_name} se sumó al plan {plan.name} desde la "
            "página (pago simulado).",
        )
    )
    await db.commit()
    return PlanJoined(plan_name=plan.name, renews_on=membership.renews_on)


@router.get("/businesses/{slug}/popular-times", responses=NOT_FOUND)
async def popular_times(slug: str, db: DbSession) -> list[PopularHour]:
    """For each weekday, the 3 hours most booked in the last 90 days, busiest first."""
    business = await _business(db, slug)
    at = now()
    tz = ZoneInfo(business.timezone)
    counts: dict[int, Counter[int]] = defaultdict(Counter)
    for starts_at in await db.scalars(
        select(Booking.starts_at).where(
            Booking.business_id == business.id,
            Booking.starts_at >= at - timedelta(days=90),
            Booking.starts_at < at + timedelta(days=30),
            Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
        )
    ):
        local = starts_at.astimezone(tz)
        counts[local.weekday()][local.hour] += 1
    return [
        PopularHour(weekday=day, hours=[hour for hour, _ in counts[day].most_common(3)])
        for day in range(7)
        if counts[day]
    ]


@router.get("/businesses/{slug}/soonest-by-pro", responses=NOT_FOUND)
async def next_free(
    slug: str,
    db: DbSession,
    service_id: int,
    days: Annotated[int, Query(ge=1, le=30)] = 14,
) -> list[NextFree]:
    """Each professional's soonest free time for the service, in the next days."""
    business = await _business(db, slug)
    service = await db.scalar(
        select(Service)
        .where(
            Service.id == service_id,
            Service.business_id == business.id,
            Service.is_active.is_(True),
            Service.online.is_(True),
        )
        .options(selectinload(Service.resources))
    )
    if service is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
    at = now()
    await expire_holds(db, at)
    ids = active_resource_ids(service, None)
    resources = list(
        await db.scalars(
            select(Resource)
            .where(
                Resource.id.in_(ids),
                Resource.is_active.is_(True),
                Resource.online.is_(True),
            )
            .order_by(Resource.id)
        )
    )
    soonest: dict[int, datetime] = {}
    today = local_day(business, at)
    for offset in range(days):
        if len(soonest) == len(resources):
            break
        slots = await free_slots(
            db, business, service, today + timedelta(days=offset), [r.id for r in resources], at
        )
        for start in sorted(slots):
            if start <= at:
                continue
            for rid in slots[start]:
                soonest.setdefault(rid, start)
    return [NextFree(resource_id=r.id, name=r.name, starts_at=soonest.get(r.id)) for r in resources]


@router.get("/links/{code}", responses=NOT_FOUND)
async def link_info(code: str, db: DbSession) -> PublicLink:
    """A link that works once: where it goes and whether it was used."""
    link = await db.scalar(select(OneTimeLink).where(OneTimeLink.code == code.upper()))
    if link is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "link_not_found")
    business = await db.get_one(Business, link.business_id)
    return PublicLink(
        business_slug=business.slug,
        service_id=link.service_id,
        label=link.label,
        used=link.used_at is not None,
    )


@router.post("/bookings/{token}/on-the-way", responses={**NOT_FOUND, 409: {"model": ErrorRead}})
async def on_the_way(token: str, db: DbSession) -> PublicBookingRead:
    """The customer says they're on their way; the agenda shows it. 409 not_active."""
    from app.bookings import public_view

    at = now()
    booking = await _booking(db, token)
    if booking.status not in ACTIVE_STATUSES:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_active")
    booking.on_the_way_at = at
    await db.commit()
    return await public_view(db, booking, at)


@router.post("/bookings/{token}/contact", responses=NOT_FOUND)
async def choose_contact(token: str, body: ContactChoice, db: DbSession) -> PublicBookingRead:
    """How the customer prefers the business to write to them."""
    from app.bookings import public_view

    booking = await _booking(db, token)
    customer = await db.get_one(Customer, booking.customer_id)
    customer.contact_preference = body.contact_preference
    await db.commit()
    return await public_view(db, booking, now())


@router.get("/bookings/{token}/my-data", responses=NOT_FOUND)
async def my_data(token: str, db: DbSession) -> MyData:
    """Everything the business keeps of the customer: their details and every booking."""
    booking = await _booking(db, token)
    business = await db.get_one(Business, booking.business_id)
    customer = await db.get_one(Customer, booking.customer_id)
    rows = await db.execute(
        select(Booking, Service.name)
        .join(Service, Service.id == Booking.service_id)
        .where(Booking.customer_id == customer.id)
        .order_by(Booking.starts_at)
    )
    membership = await db.scalar(
        select(MembershipPlan.name)
        .join(Membership, Membership.plan_id == MembershipPlan.id)
        .where(Membership.customer_id == customer.id, Membership.ended_at.is_(None))
        .limit(1)
    )
    data = MyData(
        business_name=business.name,
        full_name=customer.full_name,
        phone=customer.phone,
        email=customer.email,
        bookings=[
            {
                "service": name,
                "starts_at": b.starts_at.isoformat(),
                "status": b.status.value,
                "price_minor": b.price_minor,
                "note": b.note,
            }
            for b, name in rows
        ],
        debt_minor=await debt_of(db, customer.id),
        membership=membership or "",
    )
    await db.commit()
    return data
