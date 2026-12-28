"""What the business spends, and what's left of a day's or a month's income."""

from collections import defaultdict
from datetime import date, datetime, time, timedelta
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, Response, status
from sqlalchemy import select
from sqlalchemy.orm import selectinload

from app.auth import DbSession, OwnerUser
from app.bookings import now
from app.csvfile import csv_response
from app.models import (
    Booking,
    Business,
    CounterPayment,
    Expense,
    Payment,
    PaymentStatus,
    Product,
    ProductSale,
)
from app.schemas import (
    CategoryTotal,
    ErrorRead,
    ExpenseCreate,
    ExpenseRead,
    FixedCopied,
    FixedCopy,
    ResultDay,
    ResultsRead,
)

router = APIRouter(tags=["expenses"])

LONGEST_RANGE_DAYS = 366


def _range(from_: date, to: date) -> None:
    if to < from_ or (to - from_).days >= LONGEST_RANGE_DAYS:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_range")


@router.get("/api/expenses", responses={422: {"model": ErrorRead}})
async def list_expenses(
    user: OwnerUser,
    db: DbSession,
    from_: Annotated[date, Query(alias="from")],
    to: Annotated[date, Query()],
) -> list[ExpenseRead]:
    """The expenses between two local dates, both included, newest first. When the business
    asked for it, the month before's fixed expenses are copied into this month first."""
    _range(from_, to)
    business = await db.get_one(Business, user.business_id)
    this_month = now().astimezone(ZoneInfo(business.timezone)).date().replace(day=1)
    if (
        business.auto_fixed_expenses
        and from_ <= this_month + timedelta(days=31)
        and to >= this_month
    ):
        await copy_fixed(FixedCopy(month=this_month), user, db)
    items = await db.scalars(
        select(Expense)
        .where(Expense.business_id == user.business_id, Expense.day >= from_, Expense.day <= to)
        .order_by(Expense.day.desc(), Expense.id.desc())
    )
    return [ExpenseRead.model_validate(item) for item in items]


@router.post(
    "/api/expenses", status_code=status.HTTP_201_CREATED, responses={403: {"model": ErrorRead}}
)
async def add_expense(body: ExpenseCreate, user: OwnerUser, db: DbSession) -> ExpenseRead:
    expense = Expense(business_id=user.business_id, created_by=user.id, **body.model_dump())
    db.add(expense)
    await db.commit()
    return ExpenseRead.model_validate(expense)


@router.post("/api/expenses/copy-fixed", responses={403: {"model": ErrorRead}})
async def copy_fixed(body: FixedCopy, user: OwnerUser, db: DbSession) -> FixedCopied:
    """Copy the month before's fixed expenses into `month`, on the same day number (the last day
    when the month is shorter). One that's already there, same category, detail and amount, is
    left out, so copying twice adds nothing."""
    first = body.month.replace(day=1)
    previous = (first - timedelta(days=1)).replace(day=1)
    following = (first + timedelta(days=32)).replace(day=1)
    source = list(
        await db.scalars(
            select(Expense)
            .where(
                Expense.business_id == user.business_id,
                Expense.fixed.is_(True),
                Expense.day >= previous,
                Expense.day < first,
            )
            .order_by(Expense.day, Expense.id)
        )
    )
    there = {
        (item.category, item.description, item.amount_minor)
        for item in await db.scalars(
            select(Expense).where(
                Expense.business_id == user.business_id,
                Expense.day >= first,
                Expense.day < following,
            )
        )
    }
    last_day = (following - timedelta(days=1)).day
    copied = 0
    for item in source:
        key = (item.category, item.description, item.amount_minor)
        if key in there:
            continue
        there.add(key)
        db.add(
            Expense(
                business_id=user.business_id,
                day=first.replace(day=min(item.day.day, last_day)),
                category=item.category,
                description=item.description,
                amount_minor=item.amount_minor,
                method=item.method,
                fixed=True,
                created_by=user.id,
            )
        )
        copied += 1
    await db.commit()
    return FixedCopied(copied=copied, skipped=len(source) - copied)


@router.delete(
    "/api/expenses/{expense_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}},
)
async def delete_expense(expense_id: int, user: OwnerUser, db: DbSession) -> None:
    expense = await db.scalar(
        select(Expense).where(Expense.id == expense_id, Expense.business_id == user.business_id)
    )
    if expense is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "expense_not_found")
    await db.delete(expense)
    await db.commit()


@router.get("/api/results", responses={403: {"model": ErrorRead}, 422: {"model": ErrorRead}})
async def results(
    user: OwnerUser,
    db: DbSession,
    from_: Annotated[date, Query(alias="from")],
    to: Annotated[date, Query()],
) -> ResultsRead:
    """Income, tips and expenses between two local dates, both included, with the net, the
    expenses by category and each day's totals."""
    _range(from_, to)
    business = await db.get_one(Business, user.business_id)
    tz = ZoneInfo(business.timezone)
    start = datetime.combine(from_, time(), tzinfo=tz)
    end = datetime.combine(to + timedelta(days=1), time(), tzinfo=tz)
    income: dict[date, int] = defaultdict(int)
    tips = 0

    def local(at: datetime) -> date:
        return at.astimezone(tz).date()

    here = await db.execute(
        select(
            CounterPayment.created_at, CounterPayment.amount_minor, CounterPayment.tip_minor
        ).where(
            CounterPayment.business_id == business.id,
            CounterPayment.created_at >= start,
            CounterPayment.created_at < end,
        )
    )
    for at, amount, tip in here:
        income[local(at)] += amount
        tips += tip
    online = await db.execute(
        select(Payment.updated_at, Payment.amount_minor)
        .join(Booking, Booking.id == Payment.booking_id)
        .where(
            Booking.business_id == business.id,
            Payment.status == PaymentStatus.APPROVED,
            Payment.updated_at >= start,
            Payment.updated_at < end,
        )
    )
    for at, amount in online:
        income[local(at)] += amount
    sold = await db.execute(
        select(ProductSale.created_at, ProductSale.quantity, ProductSale.unit_price_minor).where(
            ProductSale.business_id == business.id,
            ProductSale.created_at >= start,
            ProductSale.created_at < end,
        )
    )
    for at, quantity, price in sold:
        income[local(at)] += quantity * price
    spent: dict[date, int] = defaultdict(int)
    categories: dict[str, int] = defaultdict(int)
    expenses = await db.scalars(
        select(Expense).where(
            Expense.business_id == business.id, Expense.day >= from_, Expense.day <= to
        )
    )
    for expense in expenses:
        spent[expense.day] += expense.amount_minor
        categories[expense.category] += expense.amount_minor
    income_minor = sum(income.values())
    expenses_minor = sum(spent.values())
    return ResultsRead(
        from_=from_,
        to=to,
        currency=business.currency,
        income_minor=income_minor,
        tips_minor=tips,
        expenses_minor=expenses_minor,
        net_minor=income_minor - expenses_minor,
        categories=[
            CategoryTotal(category=name, amount_minor=amount)
            for name, amount in sorted(categories.items(), key=lambda kv: (-kv[1], kv[0]))
        ],
        days=[
            ResultDay(day=day, income_minor=income.get(day, 0), expenses_minor=spent.get(day, 0))
            for day in sorted(set(income) | set(spent))
        ],
    )


def _money(minor: int) -> str:
    return f"{minor / 100:.2f}" if minor else ""


METHOD_NAMES = {"cash": "efectivo", "transfer": "transferencia", "card": "tarjeta", "other": "otro"}


@router.get(
    "/api/cash/export.csv", responses={403: {"model": ErrorRead}, 422: {"model": ErrorRead}}
)
async def export_cash(
    user: OwnerUser,
    db: DbSession,
    from_: Annotated[date, Query(alias="from")],
    to: Annotated[date, Query()],
) -> Response:
    """Every movement between two local dates, both included, as a CSV: payments at the
    business with their tips, online payments, products sold and expenses, in time order."""
    _range(from_, to)
    business = await db.get_one(Business, user.business_id)
    tz = ZoneInfo(business.timezone)
    start = datetime.combine(from_, time(), tzinfo=tz)
    end = datetime.combine(to + timedelta(days=1), time(), tzinfo=tz)
    # (when, kind, method, detail, income, expense, tip); expenses have a day and no time.
    rows: list[tuple[datetime, str, str, str, int, int, int]] = []
    here = await db.scalars(
        select(CounterPayment).where(
            CounterPayment.business_id == business.id,
            CounterPayment.created_at >= start,
            CounterPayment.created_at < end,
        )
    )
    bookings = {}
    for item in here:
        if item.booking_id not in bookings:
            bookings[item.booking_id] = await db.scalar(
                select(Booking)
                .where(Booking.id == item.booking_id)
                .options(selectinload(Booking.customer), selectinload(Booking.service))
            )
        booking = bookings[item.booking_id]
        detail = f"{booking.customer.full_name} · {booking.service.name}" if booking else ""
        if item.note:
            detail = f"{detail} · {item.note}" if detail else item.note
        rows.append(
            (
                item.created_at,
                "cobro",
                item.method.value,
                detail,
                item.amount_minor,
                0,
                item.tip_minor,
            )
        )
    online = await db.execute(
        select(Payment, Booking)
        .join(Booking, Booking.id == Payment.booking_id)
        .where(
            Booking.business_id == business.id,
            Payment.status == PaymentStatus.APPROVED,
            Payment.updated_at >= start,
            Payment.updated_at < end,
        )
        .options(selectinload(Booking.customer), selectinload(Booking.service))
    )
    for payment, booking in online:
        detail = f"{booking.customer.full_name} · {booking.service.name}"
        rows.append((payment.updated_at, "online", "", detail, payment.amount_minor, 0, 0))
    sold = await db.execute(
        select(ProductSale, Product.name)
        .join(Product, Product.id == ProductSale.product_id)
        .where(
            ProductSale.business_id == business.id,
            ProductSale.created_at >= start,
            ProductSale.created_at < end,
        )
    )
    for sale, name in sold:
        rows.append(
            (
                sale.created_at,
                "venta",
                sale.method.value,
                f"{name} x{sale.quantity}",
                sale.quantity * sale.unit_price_minor,
                0,
                0,
            )
        )
    spent = await db.scalars(
        select(Expense).where(
            Expense.business_id == business.id, Expense.day >= from_, Expense.day <= to
        )
    )
    for expense in spent:
        detail = " · ".join(part for part in (expense.category, expense.description) if part)
        # An expense has no time: it goes first on its day.
        rows.append(
            (
                datetime.combine(expense.day, time(), tzinfo=tz),
                "gasto",
                expense.method.value,
                detail,
                0,
                expense.amount_minor,
                0,
            )
        )
    rows.sort(key=lambda row: (row[0], row[1]))
    header = ("fecha", "hora", "tipo", "medio", "detalle", "ingreso", "gasto", "propina")
    lines = [
        (
            at.astimezone(tz).date().isoformat(),
            "" if kind == "gasto" else f"{at.astimezone(tz):%H:%M}",
            kind,
            METHOD_NAMES.get(method, method),
            detail,
            _money(income),
            _money(expense),
            _money(tip),
        )
        for at, kind, method, detail, income, expense, tip in rows
    ]
    return csv_response(f"caja-{from_}-{to}.csv", header, lines)
