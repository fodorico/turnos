"""Memberships, fees for cancelling late or not coming, the supplies a visit uses up and the
owner's summaries. Everything stays simulated: no card is charged and no message leaves."""

import calendar
from datetime import date, datetime, timedelta
from zoneinfo import ZoneInfo

from sqlalchemy import func, or_, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.availability import day_bounds
from app.models import (
    Booking,
    BookingStatus,
    Business,
    ChargeKind,
    Customer,
    CustomerCharge,
    Membership,
    MembershipPlan,
    NotificationKind,
    Product,
    ServiceSupply,
    StaffMessage,
)


def amount(minor: int, currency: str = "ARS") -> str:
    """ "$ 1.500" (or "$ 1.500,50"), the way the messages say money."""
    whole, cents = divmod(minor, 100)
    text = f"{whole:,}".replace(",", ".")
    if cents:
        text += f",{cents:02d}"
    sign = "US$" if currency == "USD" else "$"
    return f"{sign} {text}"


def add_months(day: date, months: int) -> date:
    """The same day `months` later, or the month's last day when it's shorter."""
    month = day.month - 1 + months
    year = day.year + month // 12
    month = month % 12 + 1
    return date(year, month, min(day.day, calendar.monthrange(year, month)[1]))


def local_day(business: Business, at: datetime) -> date:
    return at.astimezone(ZoneInfo(business.timezone)).date()


async def renew_memberships(db: AsyncSession, business: Business, at: datetime) -> None:
    """Move every active membership past its renewal day to the next month (there's no
    scheduler yet: reading them does it), and queue the "renews in 3 days" message once."""
    from app.notify import queue

    today = local_day(business, at)
    rows = await db.execute(
        select(Membership, MembershipPlan, Customer)
        .join(MembershipPlan, MembershipPlan.id == Membership.plan_id)
        .join(Customer, Customer.id == Membership.customer_id)
        .where(Membership.business_id == business.id, Membership.ended_at.is_(None))
    )
    for membership, plan, customer in rows:
        if membership.paused_at is not None:
            continue
        while membership.renews_on <= today:
            membership.renews_on = add_months(membership.renews_on, 1)
        if membership.renews_on - today <= timedelta(days=3) and (
            membership.notice_for != membership.renews_on
        ):
            membership.notice_for = membership.renews_on
            await queue(
                db,
                business,
                customer,
                NotificationKind.MEMBERSHIP,
                f"Hola {customer.full_name.split()[0] if customer.full_name else ''}, tu plan "
                f"{plan.name} en {business.name} se renueva el "
                f"{membership.renews_on.day}/{membership.renews_on.month} "
                f"({amount(plan.price_minor, business.currency)}).",
                at,
            )


async def active_membership(
    db: AsyncSession, customer_id: int, day: date
) -> tuple[Membership, MembershipPlan] | None:
    """The customer's membership that counts on that day: not ended, not paused, started."""
    row = (
        await db.execute(
            select(Membership, MembershipPlan)
            .join(MembershipPlan, MembershipPlan.id == Membership.plan_id)
            .where(
                or_(
                    Membership.customer_id == customer_id,
                    Membership.partner_customer_id == customer_id,
                ),
                Membership.ended_at.is_(None),
                Membership.paused_at.is_(None),
                Membership.started_on <= day,
            )
            .order_by(Membership.id.desc())
            .limit(1)
        )
    ).first()
    return (row[0], row[1]) if row is not None else None


def period_start(membership: Membership, day: date) -> date:
    """The first day of the month of membership `day` is in."""
    start = membership.renews_on
    while start > day:
        start = add_months(start, -1)
    return max(start, membership.started_on)


async def included_left(
    db: AsyncSession,
    business: Business,
    membership: Membership,
    plan: MembershipPlan,
    day: date,
    except_booking: int | None = None,
) -> int:
    """The bookings the plan still includes in the month `day` is in: the plan's number less
    the customer's bookings that month that aren't cancelled or expired."""
    if plan.included_per_month <= 0:
        return 0
    start = period_start(membership, day)
    end = add_months(start, 1)
    tz = ZoneInfo(business.timezone)
    # A shared membership's visits count for both people.
    query = select(func.count(Booking.id)).where(
        Booking.customer_id.in_(
            [membership.customer_id]
            + ([membership.partner_customer_id] if membership.partner_customer_id else [])
        ),
        Booking.starts_at >= day_bounds(start, tz)[0],
        Booking.starts_at < day_bounds(end, tz)[0],
        Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
    )
    if except_booking is not None:
        query = query.where(Booking.id != except_booking)
    used = await db.scalar(query) or 0
    return max(0, plan.included_per_month - used)


async def member_percent_for(
    db: AsyncSession, business: Business, customer: Customer, starts_at: datetime
) -> int:
    """The percent off a booking gets from the customer's membership: all of it while the plan
    still includes bookings that month, its discount otherwise; 0 without one."""
    day = local_day(business, starts_at)
    found = await active_membership(db, customer.id, day)
    if found is None:
        return 0
    membership, plan = found
    if await included_left(db, business, membership, plan, day) > 0:
        return 100
    return plan.discount_percent


async def debt_of(db: AsyncSession, customer_id: int) -> int:
    """What the customer owes in fees not paid or waived."""
    return (
        await db.scalar(
            select(func.coalesce(func.sum(CustomerCharge.amount_minor), 0)).where(
                CustomerCharge.customer_id == customer_id,
                CustomerCharge.paid_at.is_(None),
                CustomerCharge.waived_at.is_(None),
            )
        )
        or 0
    )


def cancel_fee(business: Business, booking: Booking, at: datetime) -> int:
    """The fee for cancelling now: the business's late fee inside its hours before the start."""
    if business.late_cancel_fee_minor <= 0 or business.late_cancel_hours <= 0:
        return 0
    if at < booking.starts_at - timedelta(hours=business.late_cancel_hours):
        return 0
    return business.late_cancel_fee_minor


async def add_charge(
    db: AsyncSession,
    business: Business,
    booking: Booking,
    customer: Customer,
    kind: ChargeKind,
    amount_minor: int,
    at: datetime,
) -> CustomerCharge | None:
    """Keep the fee as the customer's debt, with the professional's part, and tell them
    (simulated). One per booking."""
    from app.notify import queue

    if amount_minor <= 0:
        return None
    existing = await db.scalar(
        select(CustomerCharge).where(CustomerCharge.booking_id == booking.id)
    )
    if existing is not None:
        return None
    charge = CustomerCharge(
        business_id=business.id,
        customer_id=customer.id,
        booking_id=booking.id,
        resource_id=booking.resource_id,
        kind=kind,
        amount_minor=amount_minor,
        staff_minor=(amount_minor * business.fee_staff_percent + 50) // 100,
    )
    db.add(charge)
    why = "por cancelar con poca anticipación" if kind == ChargeKind.LATE_CANCEL else "por no venir"
    await queue(
        db,
        business,
        customer,
        NotificationKind.CHARGE,
        f"Hola {customer.full_name.split()[0] if customer.full_name else ''}, {business.name} "
        f"sumó un cargo de {amount(amount_minor, business.currency)} {why} a tu turno. Lo podés "
        "pagar en tu próxima visita.",
        at,
        booking,
    )
    await db.flush()
    return charge


async def waive_booking_charge(db: AsyncSession, booking: Booking, at: datetime) -> None:
    """The no-show was corrected: its fee, when unpaid, doesn't count anymore."""
    charge = await db.scalar(
        select(CustomerCharge).where(
            CustomerCharge.booking_id == booking.id, CustomerCharge.paid_at.is_(None)
        )
    )
    if charge is not None and charge.waived_at is None:
        charge.waived_at = at


async def use_supplies(db: AsyncSession, business: Business, booking: Booking) -> None:
    """Take the supplies of the service from the stock, and tell the business (simulated) when
    one gets to its warning level."""
    rows = await db.execute(
        select(ServiceSupply, Product)
        .join(Product, Product.id == ServiceSupply.product_id)
        .where(ServiceSupply.service_id == booking.service_id)
    )
    for supply, product in rows:
        if product.stock is None:
            continue
        before = product.stock
        product.stock = max(0, product.stock - supply.quantity * max(1, booking.seats))
        from app.api.toolbox import record_move

        record_move(db, product, product.stock - before, "service", note=f"Turno {booking.id}")
        await low_stock_alert(db, business, product, before)


async def low_stock_alert(
    db: AsyncSession, business: Business, product: Product, before: int | None
) -> None:
    """A message to the business when the product's stock just got to its warning level."""
    if product.stock is None or product.low_stock_at <= 0:
        return
    if product.stock <= product.low_stock_at and (before is None or before > product.low_stock_at):
        db.add(
            StaffMessage(
                business_id=business.id,
                kind="low_stock",
                to=business.whatsapp or business.phone or business.name,
                body=f"Quedan {product.stock} de {product.name}. Conviene reponer"
                + (f" ({product.supplier})." if product.supplier else "."),
            )
        )


async def owner_summaries(db: AsyncSession, business: Business, at: datetime) -> None:
    """Yesterday's summary and last week's (on Mondays), to the owner's phone (simulated), once
    each. Like the birthday messages, they're written when the outbox is read."""
    if not (business.daily_summary or business.weekly_summary):
        return
    to = business.whatsapp or business.phone or business.name
    today = local_day(business, at)
    tz = ZoneInfo(business.timezone)

    async def summary(kind: str, first: date, last: date, label: str) -> None:
        tag = f"{kind}:{first.isoformat()}"
        done = await db.scalar(
            select(StaffMessage.id)
            .where(
                StaffMessage.business_id == business.id,
                StaffMessage.kind == kind,
                StaffMessage.body.startswith(f"[{tag}]"),
            )
            .limit(1)
        )
        if done is not None:
            return
        start = day_bounds(first, tz)[0]
        end = day_bounds(last, tz)[1]
        bookings = list(
            await db.scalars(
                select(Booking).where(
                    Booking.business_id == business.id,
                    Booking.starts_at >= start,
                    Booking.starts_at < end,
                )
            )
        )
        came = [b for b in bookings if b.status == BookingStatus.COMPLETED]
        missed = sum(1 for b in bookings if b.status == BookingStatus.NO_SHOW)
        cancelled = sum(1 for b in bookings if b.status == BookingStatus.CANCELLED)
        earned = sum(b.price_minor for b in came)
        tomorrow_start, tomorrow_end = day_bounds(today, tz)
        upcoming = (
            await db.scalar(
                select(func.count(Booking.id)).where(
                    Booking.business_id == business.id,
                    Booking.starts_at >= tomorrow_start,
                    Booking.starts_at < tomorrow_end,
                    Booking.status.in_(
                        (
                            BookingStatus.CONFIRMED,
                            BookingStatus.PENDING_DEPOSIT,
                            BookingStatus.PENDING_APPROVAL,
                        )
                    ),
                )
            )
            or 0
        )
        db.add(
            StaffMessage(
                business_id=business.id,
                kind=kind,
                to=to,
                body=f"[{tag}] {label}: {len(came)} atendidos, {missed} no vinieron, "
                f"{cancelled} cancelados, {amount(earned, business.currency)} en turnos. "
                f"Hoy hay {upcoming} turnos.",
            )
        )

    yesterday = today - timedelta(days=1)
    if business.daily_summary:
        await summary("daily_summary", yesterday, yesterday, "Resumen de ayer")
    if business.weekly_summary and today.weekday() == 0:
        await summary(
            "weekly_summary", today - timedelta(days=7), yesterday, "Resumen de la semana"
        )
