"""What the business can learn from its bookings: reports and reviews."""

from collections import Counter, defaultdict
from datetime import UTC, date, datetime, time, timedelta
from itertools import pairwise, takewhile
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, Response, status
from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.auth import CurrentUser, DbSession, OwnerUser
from app.availability import day_bounds
from app.bookings import now
from app.csvfile import csv_response
from app.models import (
    ACTIVE_STATUSES,
    Booking,
    BookingSource,
    BookingStatus,
    Business,
    CancelledBy,
    Closure,
    CounterPayment,
    Customer,
    CustomerPackage,
    Expense,
    GiftCard,
    Package,
    PageView,
    Payment,
    PaymentStatus,
    Product,
    ProductSale,
    Resource,
    Review,
    Service,
    TimeOff,
    WaitlistEntry,
    WorkingHours,
)
from app.schemas import (
    BusyHour,
    CashMethodTotal,
    CategoryReport,
    DayTotal,
    ErrorRead,
    ExpenseBudget,
    ExpenseCategoryReport,
    MonthGoal,
    MonthTotals,
    NoShowCustomer,
    Overrun,
    PeriodTotals,
    ProductCategoryReport,
    ProductReport,
    ReasonCount,
    ReportExtras,
    ReportRead,
    ResourceReport,
    ReviewRead,
    ReviewUpdate,
    ServiceCount,
    ServiceReport,
    TopCustomer,
    YearReportRead,
    ZoneTotal,
)

router = APIRouter(tags=["insights"])


def _minutes(a: datetime, b: datetime) -> int:
    return int((b - a).total_seconds() // 60)


def _open_minutes(
    open_at: datetime, close_at: datetime, blocked: list[tuple[datetime, datetime]]
) -> int:
    """Minutes from open_at to close_at that no blocked stretch covers."""
    pieces = [(open_at, close_at)]
    for a, b in blocked:
        rest = []
        for x, y in pieces:
            if b <= x or a >= y:
                rest.append((x, y))
                continue
            if a > x:
                rest.append((x, a))
            if b < y:
                rest.append((b, y))
        pieces = rest
    return sum(_minutes(x, y) for x, y in pieces)


def by_category(rows: list[ServiceReport], category: dict[int, str]) -> list[CategoryReport]:
    """The service rows added up by each service's category, most revenue first; none when no
    service in them has a category."""
    if not any(category.get(row.service_id, "").strip() for row in rows):
        return []
    totals: dict[str, list[int]] = defaultdict(lambda: [0, 0, 0])
    for row in rows:
        total = totals[category.get(row.service_id, "").strip()]
        total[0] += row.bookings
        total[1] += row.completed
        total[2] += row.revenue_minor
    return [
        CategoryReport(category=name, bookings=b, completed=c, revenue_minor=r)
        for name, (b, c, r) in sorted(totals.items(), key=lambda item: (-item[1][2], -item[1][0]))
    ]


def _rate(bookings: list[Booking]) -> float | None:
    """The share of no-shows among the bookings; null with none."""
    if not bookings:
        return None
    return round(sum(1 for b in bookings if b.status == BookingStatus.NO_SHOW) / len(bookings), 3)


def _by_service(attended: list[Booking], services: dict[int, Service]) -> list[ServiceCount]:
    counts: dict[str, list[int]] = defaultdict(lambda: [0, 0])
    for booking in attended:
        name = services[booking.service_id].name if booking.service_id in services else ""
        counts[name][0] += 1
        counts[name][1] += booking.price_minor
    return [
        ServiceCount(name=name, bookings=n, revenue_minor=money)
        for name, (n, money) in sorted(counts.items(), key=lambda kv: (-kv[1][1], kv[0]))
    ]


async def report_extras(
    db: AsyncSession,
    business: Business,
    bookings: list[Booking],
    services: dict[int, Service],
    start: datetime,
    end: datetime,
) -> ReportExtras:
    """The report's newer numbers for the period."""
    tz = ZoneInfo(business.timezone)
    at = now()
    extras = ReportExtras()
    online = [b for b in bookings if b.source == BookingSource.ONLINE]
    extras.online_bookings = len(online)
    leads: list[float] = []
    for booking in online:
        days = (booking.starts_at - booking.created_at).total_seconds() / 86400
        leads.append(days)
        local_days = (
            booking.starts_at.astimezone(tz).date() - booking.created_at.astimezone(tz).date()
        ).days
        bucket = 0 if local_days <= 0 else 1 if local_days <= 2 else 2 if local_days <= 7 else 3
        extras.lead_buckets[bucket] += 1
        extras.booked_at_hours[booking.created_at.astimezone(tz).hour] += 1
    extras.lead_days_average = round(sum(leads) / len(leads), 1) if leads else None
    for booking in bookings:
        if booking.status == BookingStatus.CANCELLED:
            extras.cancels_by_weekday[booking.starts_at.astimezone(tz).weekday()] += 1
        if booking.move_count > 0:
            extras.moved += 1
    upcoming = await db.execute(
        select(func.count(Booking.id), func.coalesce(func.sum(Booking.price_minor), 0)).where(
            Booking.business_id == business.id,
            Booking.status.in_(ACTIVE_STATUSES),
            Booking.starts_at >= at,
            Booking.starts_at < at + timedelta(days=30),
        )
    )
    count, worth = upcoming.one()
    extras.upcoming_bookings, extras.upcoming_minor = int(count), int(worth)
    first_day, last_day = (
        start.astimezone(tz).date(),
        (end - timedelta(seconds=1)).astimezone(tz).date(),
    )
    extras.page_views = int(
        await db.scalar(
            select(func.coalesce(func.sum(PageView.views), 0)).where(
                PageView.business_id == business.id,
                PageView.day >= first_day,
                PageView.day <= last_day,
            )
        )
        or 0
    )
    booked_services = {b.service_id for b in bookings}
    extras.unbooked_services = sorted(
        s.name for s in services.values() if s.is_active and s.id not in booked_services
    )[:20]
    zones: dict[str, list[int]] = defaultdict(lambda: [0, 0])
    for booking in bookings:
        if booking.zone and booking.status not in (BookingStatus.CANCELLED, BookingStatus.EXPIRED):
            zones[booking.zone][0] += 1
            if booking.status == BookingStatus.COMPLETED:
                zones[booking.zone][1] += booking.price_minor
    extras.zones = [
        ZoneTotal(name=name, bookings=n, revenue_minor=money)
        for name, (n, money) in sorted(zones.items(), key=lambda kv: (-kv[1][0], kv[0]))
    ]
    cards = await db.execute(
        select(func.count(GiftCard.id), func.coalesce(func.sum(GiftCard.amount_minor), 0)).where(
            GiftCard.business_id == business.id,
            GiftCard.online,
            GiftCard.created_at >= start,
            GiftCard.created_at < end,
        )
    )
    n_cards, cards_minor = cards.one()
    extras.online_gift_cards, extras.online_gift_cards_minor = int(n_cards), int(cards_minor)
    extras.online_packages = int(
        await db.scalar(
            select(func.count(CustomerPackage.id)).where(
                CustomerPackage.business_id == business.id,
                CustomerPackage.online,
                CustomerPackage.created_at >= start,
                CustomerPackage.created_at < end,
            )
        )
        or 0
    )
    waits = await db.execute(
        select(func.count(WaitlistEntry.id), func.count(WaitlistEntry.notified_at)).where(
            WaitlistEntry.business_id == business.id,
            WaitlistEntry.created_at >= start,
            WaitlistEntry.created_at < end,
            WaitlistEntry.request.is_(False),
        )
    )
    asked, notified = waits.one()
    extras.waitlist_asked, extras.waitlist_notified = int(asked), int(notified)
    visits: dict[int, list[datetime]] = defaultdict(list)
    for customer_id, starts in await db.execute(
        select(Booking.customer_id, Booking.starts_at)
        .where(Booking.business_id == business.id, Booking.status == BookingStatus.COMPLETED)
        .order_by(Booking.starts_at)
    ):
        visits[customer_id].append(starts)
    for times in visits.values():
        if start <= times[0] < end:
            extras.first_timers += 1
            if len(times) > 1 and times[1] - times[0] <= timedelta(days=60):
                extras.back_within_60 += 1
        if len(times) == 1 and times[0] < at - timedelta(days=60):
            extras.one_timers += 1
    took: dict[int, list[float]] = defaultdict(list)
    for booking in bookings:
        if booking.started_at and booking.finished_at and booking.service_id in services:
            real = (booking.finished_at - booking.started_at).total_seconds() / 60
            took[booking.service_id].append(real - _minutes(booking.starts_at, booking.ends_at))
    extras.overruns = sorted(
        (
            Overrun(
                name=services[sid].name,
                visits=len(diffs),
                average_minutes=round(sum(diffs) / len(diffs), 1),
            )
            for sid, diffs in took.items()
        ),
        key=lambda row: -row.average_minutes,
    )
    liked: Counter[str] = Counter()
    for praise in await db.scalars(
        select(Review.praise).where(
            Review.business_id == business.id,
            Review.created_at >= start,
            Review.created_at < end,
        )
    ):
        liked.update(praise)
    extras.praise = [ReasonCount(reason=key, count=n) for key, n in liked.most_common()]
    extras.online_tips_minor = sum(b.online_tip_minor for b in bookings)
    return extras


def _average_gap(came: list[Booking]) -> float | None:
    """The days between one attended visit and the next of the same customer, on average."""
    visits: dict[int, list[datetime]] = defaultdict(list)
    for booking in came:
        visits[booking.customer_id].append(booking.starts_at)
    gaps = [
        (later - earlier).total_seconds() / 86400
        for times in visits.values()
        for earlier, later in pairwise(sorted(times))
    ]
    return round(sum(gaps) / len(gaps), 1) if gaps else None


@router.get("/api/reports", responses={403: {"model": ErrorRead}, 422: {"model": ErrorRead}})
async def get_report(
    user: OwnerUser,
    db: DbSession,
    from_day: Annotated[date, Query(alias="from")],
    to_day: Annotated[date, Query(alias="to")],
) -> ReportRead:
    """Bookings, revenue, no-shows and occupancy between two days, both included (at most a
    year). Occupancy is the booked time of what wasn't cancelled over the working hours, minus
    time off and closures."""
    if to_day < from_day or (to_day - from_day).days > 366:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_range")
    business = await db.get_one(Business, user.business_id)
    tz = ZoneInfo(business.timezone)
    start, _ = day_bounds(from_day, tz)
    _, end = day_bounds(to_day, tz)
    bookings = list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == business.id,
                Booking.starts_at >= start,
                Booking.starts_at < end,
            )
        )
    )
    counts: dict[BookingStatus, int] = defaultdict(int)
    for booking in bookings:
        counts[booking.status] += 1
    came = [b for b in bookings if b.status == BookingStatus.COMPLETED]
    missed = Counter(b.customer_id for b in bookings if b.status == BookingStatus.NO_SHOW)
    top_no_shows = []
    if missed:
        missed_names: dict[int, str] = {
            cid: name
            for cid, name in await db.execute(
                select(Customer.id, Customer.full_name).where(Customer.id.in_(list(missed)))
            )
        }
        top_no_shows = [
            NoShowCustomer(customer_id=cid, name=missed_names.get(cid, ""), no_shows=count)
            for cid, count in sorted(missed.items(), key=lambda kv: (-kv[1], kv[0]))[:5]
        ]
    takes_time = (BookingStatus.CONFIRMED, BookingStatus.COMPLETED, BookingStatus.NO_SHOW)
    booked = [b for b in bookings if b.status in takes_time]
    due = counts[BookingStatus.COMPLETED] + counts[BookingStatus.NO_SHOW]
    busy: dict[tuple[int, int], int] = defaultdict(int)
    for booking in bookings:
        if booking.status in (BookingStatus.CANCELLED, BookingStatus.EXPIRED):
            continue
        local = booking.starts_at.astimezone(tz)
        busy[(local.weekday(), local.hour)] += 1
    busy_hours = [
        BusyHour(weekday=weekday, hour=hour, bookings=count)
        for (weekday, hour), count in sorted(
            busy.items(), key=lambda item: (-item[1], item[0][0], item[0][1])
        )[:10]
    ]

    spent: dict[int, list[int]] = defaultdict(lambda: [0, 0])
    for booking in came:
        spent[booking.customer_id][0] += 1
        spent[booking.customer_id][1] += booking.price_minor
    best = sorted(spent.items(), key=lambda item: (-item[1][1], -item[1][0], item[0]))[:10]
    names: dict[int, str] = {}
    if best:
        rows = await db.execute(
            select(Customer.id, Customer.full_name).where(
                Customer.id.in_([customer_id for customer_id, _ in best])
            )
        )
        names = {customer_id: name for customer_id, name in rows}
    top_customers = [
        TopCustomer(
            customer_id=customer_id,
            name=names.get(customer_id, ""),
            visits=visits,
            spent_minor=amount,
        )
        for customer_id, (visits, amount) in best
    ]

    services = {
        s.id: s for s in await db.scalars(select(Service).where(Service.business_id == business.id))
    }
    by_service: dict[int, list[Booking]] = defaultdict(list)
    for booking in bookings:
        by_service[booking.service_id].append(booking)
    # Each customer's first attended visit ever, to count who started with which service.
    first_ids: set[int] = set()
    if came:
        firsts = (
            select(Booking.id, Booking.customer_id, Booking.starts_at)
            .where(
                Booking.customer_id.in_({b.customer_id for b in came}),
                Booking.status == BookingStatus.COMPLETED,
            )
            .order_by(Booking.customer_id, Booking.starts_at, Booking.id)
        )
        seen: set[int] = set()
        for booking_id, customer_id, _ in await db.execute(firsts):
            if customer_id not in seen:
                seen.add(customer_id)
                first_ids.add(booking_id)
    service_rows = sorted(
        (
            ServiceReport(
                service_id=service_id,
                name=services[service_id].name if service_id in services else "",
                bookings=len(items),
                completed=sum(1 for b in items if b.status == BookingStatus.COMPLETED),
                revenue_minor=sum(
                    b.price_minor for b in items if b.status == BookingStatus.COMPLETED
                ),
                cancelled=sum(1 for b in items if b.status == BookingStatus.CANCELLED),
                no_shows=sum(1 for b in items if b.status == BookingStatus.NO_SHOW),
                new_customers=sum(1 for b in items if b.id in first_ids),
                average_ticket_minor=round(
                    sum(b.price_minor for b in items if b.status == BookingStatus.COMPLETED)
                    / max(1, sum(1 for b in items if b.status == BookingStatus.COMPLETED))
                ),
            )
            for service_id, items in by_service.items()
        ),
        key=lambda row: (-row.revenue_minor, -row.bookings),
    )
    categories = by_category(
        service_rows,
        {service_id: service.category for service_id, service in services.items()},
    )

    resources = list(await db.scalars(select(Resource).where(Resource.business_id == business.id)))
    ranges: dict[int, dict[int, list[tuple[time, time]]]] = defaultdict(lambda: defaultdict(list))
    for resource_id, weekday, starts, ends in await db.execute(
        select(
            WorkingHours.resource_id, WorkingHours.weekday, WorkingHours.starts, WorkingHours.ends
        )
        .join(Resource, Resource.id == WorkingHours.resource_id)
        .where(Resource.business_id == business.id)
    ):
        ranges[resource_id][weekday].append((starts, ends))
    off: dict[int, list[tuple[datetime, datetime]]] = defaultdict(list)
    for resource_id, off_start, off_end in await db.execute(
        select(TimeOff.resource_id, TimeOff.starts_at, TimeOff.ends_at)
        .join(Resource, Resource.id == TimeOff.resource_id)
        .where(
            Resource.business_id == business.id,
            TimeOff.starts_at < end,
            TimeOff.ends_at > start,
            TimeOff.pending.is_(False),
        )
    ):
        off[resource_id].append((off_start, off_end))
    closed = list(
        await db.execute(
            select(Closure.starts_at, Closure.ends_at).where(
                Closure.business_id == business.id, Closure.starts_at < end, Closure.ends_at > start
            )
        )
    )
    days = [from_day + timedelta(days=n) for n in range((to_day - from_day).days + 1)]
    stars: dict[int, list[int]] = defaultdict(list)
    for resource_id, rating in await db.execute(
        select(Booking.resource_id, Review.rating)
        .join(Booking, Booking.id == Review.booking_id)
        .where(
            Review.business_id == business.id,
            Review.created_at >= start,
            Review.created_at < end,
        )
    ):
        stars[resource_id].append(rating)
    tips: dict[int, int] = defaultdict(int)
    for resource_id, tip in await db.execute(
        select(CounterPayment.resource_id, CounterPayment.tip_minor).where(
            CounterPayment.business_id == business.id,
            CounterPayment.created_at >= start,
            CounterPayment.created_at < end,
        )
    ):
        tips[resource_id] += tip
    for booking in came:
        tips[booking.resource_id] += booking.online_tip_minor
    resource_rows = []
    for resource in resources:
        blocked = off[resource.id] + [(a, b) for a, b in closed]
        working = 0
        for day in days:
            for starts, ends in ranges[resource.id][day.weekday()]:
                open_at = datetime.combine(day, starts, tzinfo=tz).astimezone(UTC)
                close_at = datetime.combine(day, ends, tzinfo=tz).astimezone(UTC)
                working += _open_minutes(open_at, close_at, blocked)
        mine = [b for b in booked if b.resource_id == resource.id]
        # A group class takes its time once, however many booked it.
        times = {(b.class_key or f"booking:{b.id}"): b for b in mine}
        minutes = sum(_minutes(b.starts_at, b.ends_at) for b in times.values())
        attended = [b for b in came if b.resource_id == resource.id]
        earned = sum(b.price_minor for b in attended)
        # A service's own commission wins over the professional's.
        commission = sum(
            (
                b.price_minor
                * (
                    services[b.service_id].commission_percent
                    if b.service_id in services and services[b.service_id].commission_percent
                    else resource.commission_percent
                )
                + 50
            )
            // 100
            for b in attended
        )
        attended_minutes = sum(
            _minutes(b.starts_at, b.ends_at)
            for b in {(b.class_key or f"booking:{b.id}"): b for b in attended}.values()
        )
        if not working and not mine:
            continue
        resource_rows.append(
            ResourceReport(
                resource_id=resource.id,
                name=resource.name,
                bookings=len([b for b in bookings if b.resource_id == resource.id]),
                booked_minutes=minutes,
                working_minutes=working,
                occupancy=round(min(1.0, minutes / working), 3) if working else None,
                revenue_minor=earned,
                commission_minor=commission,
                attended_minutes=attended_minutes,
                revenue_per_hour_minor=round(earned * 60 / attended_minutes)
                if attended_minutes
                else None,
                goal_minor=resource.monthly_goal_minor,
                services=_by_service(attended, services),
                new_customers=sum(1 for b in attended if b.id in first_ids),
                tips_minor=tips.get(resource.id, 0),
                no_show_rate=_rate(
                    [
                        b
                        for b in bookings
                        if b.resource_id == resource.id
                        and b.status not in (BookingStatus.CANCELLED, BookingStatus.EXPIRED)
                    ]
                ),
                average_ticket_minor=round(earned / len(attended)) if attended else None,
                customers=len({b.customer_id for b in attended}),
                rating_average=(
                    round(sum(stars[resource.id]) / len(stars[resource.id]), 2)
                    if stars[resource.id]
                    else None
                ),
                reviews=len(stars[resource.id]),
                no_shows=sum(
                    1
                    for b in bookings
                    if b.resource_id == resource.id and b.status == BookingStatus.NO_SHOW
                ),
                cancelled=sum(
                    1
                    for b in bookings
                    if b.resource_id == resource.id and b.status == BookingStatus.CANCELLED
                ),
            )
        )
    service_stars: dict[int, list[int]] = defaultdict(list)
    for service_id, rating in await db.execute(
        select(Booking.service_id, Review.rating)
        .join(Booking, Booking.id == Review.booking_id)
        .where(
            Review.business_id == business.id,
            Review.created_at >= start,
            Review.created_at < end,
        )
    ):
        service_stars[service_id].append(rating)
    for row in service_rows:
        given = service_stars.get(row.service_id)
        if given:
            row.rating_average = round(sum(given) / len(given), 2)
    per_day: dict[date, list[int]] = {day: [0, 0] for day in days}
    for b in bookings:
        if b.status in (BookingStatus.CANCELLED, BookingStatus.EXPIRED):
            continue
        on_day = b.starts_at.astimezone(tz).date()
        if on_day in per_day:
            per_day[on_day][0] += 1
            if b.status == BookingStatus.COMPLETED:
                per_day[on_day][1] += b.price_minor
    total_working = sum(row.working_minutes for row in resource_rows)
    total_booked = sum(row.booked_minutes for row in resource_rows)

    came_ids = {b.customer_id for b in came}
    returning = 0
    if came_ids:
        returning = len(
            set(
                await db.scalars(
                    select(Booking.customer_id)
                    .where(
                        Booking.business_id == business.id,
                        Booking.customer_id.in_(came_ids),
                        Booking.status == BookingStatus.COMPLETED,
                        Booking.starts_at < start,
                    )
                    .distinct()
                )
            )
        )

    first_visits = (
        select(Booking.customer_id, func.min(Booking.starts_at).label("first"))
        .where(Booking.business_id == business.id)
        .group_by(Booking.customer_id)
        .subquery()
    )
    new_customers = await db.scalar(
        select(func.count())
        .select_from(first_visits)
        .where(first_visits.c.first >= start, first_visits.c.first < end)
    )
    referrals = await db.scalar(
        select(func.count())
        .select_from(first_visits)
        .join(Customer, Customer.id == first_visits.c.customer_id)
        .where(
            first_visits.c.first >= start,
            first_visits.c.first < end,
            Customer.referred_by_id.is_not(None),
        )
    )
    # Each attended customer's first attended visit ever, to tell first visits from returns.
    first_came: dict[int, datetime] = {}
    if came:
        first_came = dict(
            (
                await db.execute(
                    select(Booking.customer_id, func.min(Booking.starts_at))
                    .where(
                        Booking.customer_id.in_({b.customer_id for b in came}),
                        Booking.status == BookingStatus.COMPLETED,
                    )
                    .group_by(Booking.customer_id)
                )
            ).all()
        )
    first_visit_revenue = sum(
        b.price_minor for b in came if first_came.get(b.customer_id) == b.starts_at
    )
    length = (to_day - from_day).days + 1
    before_to = from_day - timedelta(days=1)
    before_from = before_to - timedelta(days=length - 1)
    before_start, _ = day_bounds(before_from, tz)
    _, before_end = day_bounds(before_to, tz)
    before = list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == business.id,
                Booking.starts_at >= before_start,
                Booking.starts_at < before_end,
            )
        )
    )
    previous = PeriodTotals(
        from_day=before_from,
        to_day=before_to,
        bookings=len(before),
        completed=sum(1 for b in before if b.status == BookingStatus.COMPLETED),
        no_shows=sum(1 for b in before if b.status == BookingStatus.NO_SHOW),
        cancelled=sum(1 for b in before if b.status == BookingStatus.CANCELLED),
        revenue_minor=sum(b.price_minor for b in before if b.status == BookingStatus.COMPLETED),
    )
    try:
        year_from, year_to = (
            from_day.replace(year=from_day.year - 1),
            to_day.replace(year=to_day.year - 1),
        )
    except ValueError:
        # February 29th has no day a year before; the 28th stands in.
        year_from = (from_day - timedelta(days=1)).replace(year=from_day.year - 1)
        year_to = (to_day - timedelta(days=1)).replace(year=to_day.year - 1)
    year_start, _ = day_bounds(year_from, tz)
    _, year_end = day_bounds(year_to, tz)
    a_year_before = list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == business.id,
                Booking.starts_at >= year_start,
                Booking.starts_at < year_end,
            )
        )
    )
    year_ago = (
        PeriodTotals(
            from_day=year_from,
            to_day=year_to,
            bookings=len(a_year_before),
            completed=sum(1 for b in a_year_before if b.status == BookingStatus.COMPLETED),
            no_shows=sum(1 for b in a_year_before if b.status == BookingStatus.NO_SHOW),
            cancelled=sum(1 for b in a_year_before if b.status == BookingStatus.CANCELLED),
            revenue_minor=sum(
                b.price_minor for b in a_year_before if b.status == BookingStatus.COMPLETED
            ),
        )
        if a_year_before
        else None
    )
    month_goal = None
    if business.monthly_goal_minor > 0:
        first = to_day.replace(day=1)
        next_first = (first + timedelta(days=32)).replace(day=1)
        month_start, _ = day_bounds(first, tz)
        month_end, _ = day_bounds(next_first, tz)
        month_revenue = await db.scalar(
            select(func.coalesce(func.sum(Booking.price_minor), 0)).where(
                Booking.business_id == business.id,
                Booking.status == BookingStatus.COMPLETED,
                Booking.starts_at >= month_start,
                Booking.starts_at < month_end,
            )
        )
        month_goal = MonthGoal(
            month=first, goal_minor=business.monthly_goal_minor, revenue_minor=month_revenue or 0
        )
    expense_budget = None
    if business.expense_budget_minor > 0:
        first = to_day.replace(day=1)
        next_first = (first + timedelta(days=32)).replace(day=1)
        spent = await db.scalar(
            select(func.coalesce(func.sum(Expense.amount_minor), 0)).where(
                Expense.business_id == business.id,
                Expense.day >= first,
                Expense.day < next_first,
            )
        )
        expense_budget = ExpenseBudget(
            month=first, budget_minor=business.expense_budget_minor, expenses_minor=int(spent or 0)
        )
    average, review_count = (
        await db.execute(
            select(func.avg(Review.rating), func.count(Review.id)).where(
                Review.business_id == business.id,
                Review.created_at >= start,
                Review.created_at < end,
            )
        )
    ).one()
    weekdays = [0] * 7
    for booking in bookings:
        if booking.status not in (BookingStatus.CANCELLED, BookingStatus.EXPIRED):
            weekdays[booking.starts_at.astimezone(tz).weekday()] += 1
    leads = [
        (b.starts_at - b.created_at).total_seconds() / 3600
        for b in bookings
        if b.source == BookingSource.ONLINE
        and b.status != BookingStatus.EXPIRED
        and b.starts_at > b.created_at
    ]
    reasons: dict[str, int] = defaultdict(int)
    for booking in bookings:
        if booking.status == BookingStatus.CANCELLED:
            reasons[booking.cancel_reason.strip()] += 1
    sold: dict[int, list[int]] = defaultdict(lambda: [0, 0])
    for product_id, quantity, price in await db.execute(
        select(ProductSale.product_id, ProductSale.quantity, ProductSale.unit_price_minor).where(
            ProductSale.business_id == business.id,
            ProductSale.created_at >= start,
            ProductSale.created_at < end,
        )
    ):
        sold[product_id][0] += quantity
        sold[product_id][1] += quantity * price
    product_rows = (
        await db.execute(
            select(Product.id, Product.name, Product.cost_minor, Product.category).where(
                Product.business_id == business.id
            )
        )
    ).all()
    product_names = {pid: name for pid, name, _, _ in product_rows}
    product_costs = {pid: cost for pid, _, cost, _ in product_rows}
    product_groups = {pid: category for pid, _, _, category in product_rows}
    by_group: dict[str, list[int]] = defaultdict(lambda: [0, 0])
    for pid, (quantity, revenue) in sold.items():
        by_group[product_groups.get(pid, "")][0] += quantity
        by_group[product_groups.get(pid, "")][1] += revenue
    gift_sold = await db.scalar(
        select(func.coalesce(func.sum(GiftCard.amount_minor), 0)).where(
            GiftCard.business_id == business.id,
            GiftCard.created_at >= start,
            GiftCard.created_at < end,
        )
    )
    packages = (
        await db.execute(
            select(func.count(CustomerPackage.id), func.coalesce(func.sum(Package.price_minor), 0))
            .join(Package, Package.id == CustomerPackage.package_id)
            .where(
                CustomerPackage.business_id == business.id,
                CustomerPackage.created_at >= start,
                CustomerPackage.created_at < end,
            )
        )
    ).one()
    lasting = [
        b for b in bookings if b.status not in (BookingStatus.CANCELLED, BookingStatus.EXPIRED)
    ]
    insured: dict[int, str] = {}
    came_customers = {b.customer_id for b in came}
    if came_customers:
        for customer_id, insurance in await db.execute(
            select(Customer.id, Customer.insurance).where(
                Customer.id.in_(came_customers), Customer.insurance != ""
            )
        ):
            # The plan's name, without the member number after it.
            words = list(takewhile(lambda w: not any(c.isdigit() for c in w), insurance.split()))
            insured[customer_id] = " ".join(words).upper() or insurance.strip().upper()
    methods: dict[str, list[int]] = defaultdict(lambda: [0, 0, 0])
    for method, amount, tip in await db.execute(
        select(CounterPayment.method, CounterPayment.amount_minor, CounterPayment.tip_minor).where(
            CounterPayment.business_id == business.id,
            CounterPayment.created_at >= start,
            CounterPayment.created_at < end,
        )
    ):
        methods[method.value][0] += amount
        methods[method.value][1] += tip
        methods[method.value][2] += 1
    for method, quantity, price in await db.execute(
        select(ProductSale.method, ProductSale.quantity, ProductSale.unit_price_minor).where(
            ProductSale.business_id == business.id,
            ProductSale.created_at >= start,
            ProductSale.created_at < end,
        )
    ):
        methods[method.value][0] += quantity * price
        methods[method.value][2] += 1
    for amount in await db.scalars(
        select(Payment.amount_minor)
        .join(Booking, Booking.id == Payment.booking_id)
        .where(
            Booking.business_id == business.id,
            Payment.status == PaymentStatus.APPROVED,
            Payment.updated_at >= start,
            Payment.updated_at < end,
        )
    ):
        methods["online"][0] += amount
        methods["online"][2] += 1
    spent_by: dict[str, int] = defaultdict(int)
    for category, amount in await db.execute(
        select(Expense.category, Expense.amount_minor).where(
            Expense.business_id == business.id,
            Expense.day >= from_day,
            Expense.day <= to_day,
        )
    ):
        spent_by[category] += amount
    extras = await report_extras(db, business, bookings, services, start, end)
    return ReportRead(
        extras=extras,
        from_day=from_day,
        to_day=to_day,
        currency=business.currency,
        bookings=len(bookings),
        confirmed=counts[BookingStatus.CONFIRMED],
        completed=counts[BookingStatus.COMPLETED],
        no_shows=counts[BookingStatus.NO_SHOW],
        cancelled=counts[BookingStatus.CANCELLED],
        expired=counts[BookingStatus.EXPIRED],
        revenue_minor=sum(b.price_minor for b in came),
        deposits_minor=sum(b.deposit_minor for b in bookings if b.deposit_paid),
        no_show_rate=round(counts[BookingStatus.NO_SHOW] / due, 3) if due else None,
        occupancy=round(min(1.0, total_booked / total_working), 3) if total_working else None,
        new_customers=new_customers or 0,
        rating_average=round(float(average), 2) if average is not None else None,
        reviews=review_count,
        services=service_rows,
        resources=resource_rows,
        busy_hours=busy_hours,
        hour_grid=[
            BusyHour(weekday=weekday, hour=hour, bookings=count)
            for (weekday, hour), count in sorted(busy.items())
        ],
        top_customers=top_customers,
        previous=previous,
        year_ago=year_ago,
        online_revenue_minor=sum(b.price_minor for b in came if b.source == BookingSource.ONLINE),
        panel_revenue_minor=sum(b.price_minor for b in came if b.source != BookingSource.ONLINE),
        month_goal=month_goal,
        expense_budget=expense_budget,
        categories=categories,
        customers_came=len(came_ids),
        returning_customers=returning,
        average_days_between_visits=_average_gap(came),
        repeat_customers=sum(
            1 for count in Counter(b.customer_id for b in came).values() if count >= 2
        ),
        online_bookings=sum(
            1
            for b in bookings
            if b.source == BookingSource.ONLINE and b.status != BookingStatus.EXPIRED
        ),
        panel_bookings=sum(
            1
            for b in bookings
            if b.source == BookingSource.PANEL and b.status != BookingStatus.EXPIRED
        ),
        average_ticket_minor=round(sum(b.price_minor for b in came) / len(came)) if came else None,
        weekdays=weekdays,
        weekday_revenue=[
            sum(b.price_minor for b in came if b.starts_at.astimezone(tz).weekday() == day)
            for day in range(7)
        ],
        average_lead_hours=round(sum(leads) / len(leads), 1) if leads else None,
        late_cancellations=sum(
            1
            for b in bookings
            if b.status == BookingStatus.CANCELLED
            and b.cancelled_at is not None
            and b.starts_at - b.cancelled_at < timedelta(hours=24)
        ),
        top_no_shows=top_no_shows,
        days=[
            DayTotal(day=day, bookings=count, revenue_minor=earned)
            for day, (count, earned) in sorted(per_day.items())
        ],
        discounts_minor=sum(b.discount_minor for b in lasting),
        referrals=referrals or 0,
        cancelled_by_customer=sum(
            1
            for b in bookings
            if b.status == BookingStatus.CANCELLED and b.cancelled_by == CancelledBy.CUSTOMER
        ),
        cancelled_by_business=sum(
            1
            for b in bookings
            if b.status == BookingStatus.CANCELLED and b.cancelled_by == CancelledBy.BUSINESS
        ),
        first_visit_revenue_minor=first_visit_revenue,
        returning_revenue_minor=sum(b.price_minor for b in came) - first_visit_revenue,
        gift_cards_sold_minor=int(gift_sold or 0),
        gift_cards_used_minor=sum(b.gift_card_minor for b in lasting),
        packages_sold=int(packages[0] or 0),
        packages_minor=int(packages[1] or 0),
        coupons=[
            ReasonCount(reason=code, count=count)
            for code, count in Counter(
                b.coupon_code for b in lasting if b.coupon_code
            ).most_common()
        ],
        insurances=[
            ReasonCount(reason=reason, count=count)
            for reason, count in Counter(insured.values()).most_common()
        ],
        methods=[
            CashMethodTotal(method=method, amount_minor=a, tip_minor=t, count=c)
            for method, (a, t, c) in sorted(methods.items(), key=lambda item: -item[1][0])
        ],
        refs=[
            ReasonCount(reason=reason, count=count)
            for reason, count in Counter(
                b.ref
                for b in bookings
                if b.ref and b.source == BookingSource.ONLINE and b.status != BookingStatus.EXPIRED
            ).most_common()
        ],
        heard_from=[
            ReasonCount(reason=reason, count=count)
            for reason, count in Counter(
                b.heard_from for b in bookings if b.heard_from
            ).most_common()
        ],
        cancel_reasons=[
            ReasonCount(reason=reason, count=count)
            for reason, count in sorted(reasons.items(), key=lambda kv: (-kv[1], kv[0]))
        ],
        products=sorted(
            (
                ProductReport(
                    product_id=pid,
                    name=product_names.get(pid, ""),
                    quantity=quantity,
                    revenue_minor=revenue,
                    margin_minor=revenue - quantity * product_costs[pid]
                    if product_costs.get(pid)
                    else None,
                )
                for pid, (quantity, revenue) in sold.items()
            ),
            key=lambda row: (-row.revenue_minor, -row.quantity),
        ),
        product_categories=[
            ProductCategoryReport(category=category, quantity=quantity, revenue_minor=revenue)
            for category, (quantity, revenue) in sorted(
                by_group.items(), key=lambda kv: (-kv[1][1], kv[0])
            )
        ]
        if any(by_group)
        else [],
        tags=[
            ReasonCount(reason=tag, count=count)
            for tag, count in Counter(
                tag
                for tags in (
                    await db.scalars(select(Customer.tags).where(Customer.id.in_(came_customers)))
                    if came_customers
                    else []
                )
                for tag in tags
            ).most_common(20)
        ],
        expense_categories=[
            ExpenseCategoryReport(category=category, amount_minor=amount)
            for category, amount in sorted(spent_by.items(), key=lambda kv: (-kv[1], kv[0]))
        ],
    )


@router.get("/api/reviews/export.csv", responses={403: {"model": ErrorRead}})
async def export_reviews(user: OwnerUser, db: DbSession) -> Response:
    """Every review as a CSV, newest first: date, customer, service, stars, comment, reply and
    whether it's hidden."""
    rows = await db.execute(
        select(Review, Customer.full_name, Service.name)
        .join(Customer, Customer.id == Review.customer_id)
        .join(Booking, Booking.id == Review.booking_id)
        .join(Service, Service.id == Booking.service_id)
        .where(Review.business_id == user.business_id)
        .order_by(Review.created_at.desc())
    )
    return csv_response(
        "resenas.csv",
        ("fecha", "cliente", "servicio", "estrellas", "comentario", "respuesta", "oculta"),
        (
            (
                review.created_at.date().isoformat(),
                name,
                service_name,
                review.rating,
                review.comment,
                review.reply,
                "si" if review.hidden else "no",
            )
            for review, name, service_name in rows.all()
        ),
    )


@router.get("/api/reviews")
async def list_reviews(user: CurrentUser, db: DbSession) -> list[ReviewRead]:
    """The last 200 reviews, newest first, hidden ones included."""
    rows = await db.execute(
        select(Review, Customer.full_name, Service.name)
        .join(Customer, Customer.id == Review.customer_id)
        .join(Booking, Booking.id == Review.booking_id)
        .join(Service, Service.id == Booking.service_id)
        .where(Review.business_id == user.business_id)
        .order_by(Review.created_at.desc())
        .limit(200)
    )
    return [
        ReviewRead(
            id=review.id,
            booking_id=review.booking_id,
            customer_name=name,
            service_name=service_name,
            rating=review.rating,
            comment=review.comment,
            hidden=review.hidden,
            created_at=review.created_at,
            reply=review.reply,
            replied_at=review.replied_at,
            pinned=review.pinned,
            praise=review.praise,
        )
        for review, name, service_name in rows.all()
    ]


@router.patch(
    "/api/reviews/{review_id}", responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}}
)
async def update_review(
    review_id: int, body: ReviewUpdate, user: OwnerUser, db: DbSession
) -> list[ReviewRead]:
    """Hide a review from the booking page or show it again, pin it to show first, and answer
    it publicly. Returns the list."""
    review = await db.scalar(
        select(Review).where(Review.id == review_id, Review.business_id == user.business_id)
    )
    if review is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "review_not_found")
    if body.hidden is not None:
        review.hidden = body.hidden
    if body.pinned is not None:
        review.pinned = body.pinned
    if body.reply is not None and body.reply != review.reply:
        review.reply = body.reply
        review.replied_at = datetime.now(UTC) if body.reply else None
    await db.commit()
    return await list_reviews(user, db)


@router.get("/api/reports/year", responses={403: {"model": ErrorRead}, 422: {"model": ErrorRead}})
async def year_report(user: OwnerUser, db: DbSession, year: int) -> YearReportRead:
    """Each month of `year` in the business's time zone: bookings (without cancelled or expired
    ones), those that came, what they were worth and the month's expenses."""
    if not 2000 <= year <= 2100:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_range")
    business = await db.get_one(Business, user.business_id)
    tz = ZoneInfo(business.timezone)
    start, _ = day_bounds(date(year, 1, 1), tz)
    end, _ = day_bounds(date(year + 1, 1, 1), tz)
    totals = [[0, 0, 0, 0] for _ in range(12)]
    for starts_at, booking_status, price in await db.execute(
        select(Booking.starts_at, Booking.status, Booking.price_minor).where(
            Booking.business_id == business.id,
            Booking.starts_at >= start,
            Booking.starts_at < end,
        )
    ):
        if booking_status in (BookingStatus.CANCELLED, BookingStatus.EXPIRED):
            continue
        row = totals[starts_at.astimezone(tz).month - 1]
        row[0] += 1
        if booking_status == BookingStatus.COMPLETED:
            row[1] += 1
            row[2] += price
    for day, amount in await db.execute(
        select(Expense.day, Expense.amount_minor).where(
            Expense.business_id == business.id,
            Expense.day >= date(year, 1, 1),
            Expense.day < date(year + 1, 1, 1),
        )
    ):
        totals[day.month - 1][3] += amount
    joined = [0] * 12
    for (created_at,) in await db.execute(
        select(Customer.created_at).where(
            Customer.business_id == business.id,
            Customer.created_at >= start,
            Customer.created_at < end,
        )
    ):
        joined[created_at.astimezone(tz).month - 1] += 1
    return YearReportRead(
        year=year,
        currency=business.currency,
        months=[
            MonthTotals(
                month=date(year, index + 1, 1),
                bookings=row[0],
                completed=row[1],
                revenue_minor=row[2],
                expenses_minor=row[3],
                new_customers=joined[index],
            )
            for index, row in enumerate(totals)
        ],
    )
