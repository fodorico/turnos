"""Money taken at the business for bookings, and what came in each day."""

from collections import defaultdict
from datetime import date, datetime, time, timedelta
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select

from app.activity import log
from app.auth import CurrentUser, DbSession, OwnerUser
from app.bookings import now
from app.models import (
    ActivityAction,
    Booking,
    BookingStatus,
    Business,
    CashCount,
    CounterMethod,
    CounterPayment,
    Expense,
    Payment,
    PaymentStatus,
    ProductSale,
    Resource,
)
from app.schemas import (
    CashCountRead,
    CashCountUpdate,
    CashDayRead,
    CashMethodTotal,
    CashResourceTotal,
    CounterPaymentCreate,
    CounterPaymentRead,
    ErrorRead,
    ExpenseRead,
    ProductSaleRead,
)

router = APIRouter(tags=["cash"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}


async def _booking(db: DbSession, business_id: int, booking_id: int) -> Booking:
    booking = await db.scalar(
        select(Booking)
        .where(Booking.id == booking_id, Booking.business_id == business_id)
        .with_for_update()
    )
    if booking is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "booking_not_found")
    return booking


@router.get("/api/bookings/{booking_id}/counter-payments", responses=NOT_FOUND)
async def list_counter_payments(
    booking_id: int, user: CurrentUser, db: DbSession
) -> list[CounterPaymentRead]:
    await _booking(db, user.business_id, booking_id)
    rows = await db.scalars(
        select(CounterPayment)
        .where(CounterPayment.booking_id == booking_id)
        .order_by(CounterPayment.created_at, CounterPayment.id)
    )
    return [CounterPaymentRead.model_validate(item) for item in rows]


@router.post(
    "/api/bookings/{booking_id}/counter-payments",
    status_code=status.HTTP_201_CREATED,
    responses={**NOT_FOUND, 409: {"model": ErrorRead, "description": "cancelled"}},
)
async def take_counter_payment(
    booking_id: int, body: CounterPaymentCreate, user: CurrentUser, db: DbSession
) -> CounterPaymentRead:
    """Record money taken at the business for the booking: cash, a transfer or a card, with any
    tip. It lowers what the receipt shows left to pay. Not for a cancelled or expired booking
    (409 cancelled)."""
    booking = await _booking(db, user.business_id, booking_id)
    if booking.status in {BookingStatus.CANCELLED, BookingStatus.EXPIRED}:
        raise HTTPException(status.HTTP_409_CONFLICT, "cancelled")
    if body.tip_split_resource_id is not None and (
        body.tip_split_resource_id == booking.resource_id
        or not await db.scalar(
            select(Resource.id).where(
                Resource.id == body.tip_split_resource_id,
                Resource.business_id == user.business_id,
            )
        )
    ):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_tip_split")
    payment = CounterPayment(
        business_id=user.business_id,
        booking_id=booking.id,
        resource_id=booking.resource_id,
        taken_by=user.id,
        **body.model_dump(),
    )
    booking.counter_paid_minor += body.amount_minor
    db.add(payment)
    await log(
        db,
        user,
        ActivityAction.PAYMENT_TAKEN,
        now(),
        booking,
        amount_minor=body.amount_minor + body.tip_minor,
    )
    await db.commit()
    return CounterPaymentRead.model_validate(payment)


@router.delete(
    "/api/counter-payments/{payment_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    responses={**NOT_FOUND, 403: {"model": ErrorRead}},
)
async def delete_counter_payment(payment_id: int, user: OwnerUser, db: DbSession) -> None:
    """Undo a payment recorded by mistake. Only the owner can."""
    payment = await db.scalar(
        select(CounterPayment).where(
            CounterPayment.id == payment_id, CounterPayment.business_id == user.business_id
        )
    )
    if payment is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "payment_not_found")
    booking = await _booking(db, user.business_id, payment.booking_id)
    booking.counter_paid_minor = max(0, booking.counter_paid_minor - payment.amount_minor)
    await log(
        db,
        user,
        ActivityAction.PAYMENT_UNDONE,
        now(),
        booking,
        amount_minor=payment.amount_minor + payment.tip_minor,
    )
    await db.delete(payment)
    await db.commit()


@router.get("/api/cash", responses={422: {"model": ErrorRead}})
async def cash_day(user: CurrentUser, db: DbSession, day: date | None = None) -> CashDayRead:
    """What came in on `day` (the business's local date, today by default): payments taken at
    the business by method and by professional, tips, and deposits or prices paid online."""
    business = await db.get_one(Business, user.business_id)
    tz = ZoneInfo(business.timezone)
    day = day or now().astimezone(tz).date()
    start = datetime.combine(day, time(), tzinfo=tz)
    end = start + timedelta(days=1)
    here = list(
        await db.scalars(
            select(CounterPayment)
            .where(
                CounterPayment.business_id == business.id,
                CounterPayment.created_at >= start,
                CounterPayment.created_at < end,
            )
            .order_by(CounterPayment.created_at, CounterPayment.id)
        )
    )
    online = await db.scalars(
        select(Payment.amount_minor)
        .join(Booking, Booking.id == Payment.booking_id)
        .where(
            Booking.business_id == business.id,
            Payment.status == PaymentStatus.APPROVED,
            Payment.updated_at >= start,
            Payment.updated_at < end,
        )
    )
    online_minor = sum(online)
    sales = list(
        await db.scalars(
            select(ProductSale)
            .where(
                ProductSale.business_id == business.id,
                ProductSale.created_at >= start,
                ProductSale.created_at < end,
            )
            .order_by(ProductSale.created_at, ProductSale.id)
        )
    )
    methods: dict[str, list[int]] = defaultdict(lambda: [0, 0, 0])
    by_resource: dict[int, list[int]] = defaultdict(lambda: [0, 0])
    for item in here:
        totals = methods[item.method.value]
        totals[0] += item.amount_minor
        totals[1] += item.tip_minor
        totals[2] += 1
        by_resource[item.resource_id][0] += item.amount_minor
        if item.tip_split_resource_id:
            half = item.tip_minor // 2
            by_resource[item.tip_split_resource_id][1] += half
            by_resource[item.resource_id][1] += item.tip_minor - half
        else:
            by_resource[item.resource_id][1] += item.tip_minor
    for sale in sales:
        totals = methods[sale.method.value]
        totals[0] += sale.quantity * sale.unit_price_minor
        totals[2] += 1
    products_minor = sum(sale.quantity * sale.unit_price_minor for sale in sales)
    names = dict(
        (
            await db.execute(
                select(Resource.id, Resource.name).where(Resource.business_id == business.id)
            )
        ).all()
    )
    counter_minor = sum(item.amount_minor for item in here)
    tips_minor = sum(item.tip_minor for item in here)
    spent = list(
        await db.scalars(
            select(Expense)
            .where(Expense.business_id == business.id, Expense.day == day)
            .order_by(Expense.id)
        )
    )
    expenses_minor = sum(item.amount_minor for item in spent)
    return CashDayRead(
        day=day,
        currency=business.currency,
        counter_minor=counter_minor,
        tips_minor=tips_minor,
        online_minor=online_minor,
        products_minor=products_minor,
        total_minor=counter_minor + tips_minor + online_minor + products_minor,
        methods=[
            CashMethodTotal(method=method, amount_minor=a, tip_minor=t, count=c)
            for method, (a, t, c) in sorted(methods.items())
        ],
        resources=[
            CashResourceTotal(resource_id=rid, name=names.get(rid, ""), amount_minor=a, tip_minor=t)
            for rid, (a, t) in sorted(by_resource.items(), key=lambda kv: names.get(kv[0], ""))
        ],
        payments=[CounterPaymentRead.model_validate(item) for item in here],
        sales=[ProductSaleRead.model_validate(sale) for sale in sales],
        expenses_minor=expenses_minor,
        net_minor=counter_minor + online_minor + products_minor - expenses_minor,
        expenses=[ExpenseRead.model_validate(item) for item in spent],
    )


async def _count_read(db: DbSession, business: Business, day: date) -> CashCountRead:
    tz = ZoneInfo(business.timezone)
    start = datetime.combine(day, time(), tzinfo=tz)
    end = start + timedelta(days=1)
    taken = await db.execute(
        select(CounterPayment.amount_minor, CounterPayment.tip_minor).where(
            CounterPayment.business_id == business.id,
            CounterPayment.method == CounterMethod.CASH,
            CounterPayment.created_at >= start,
            CounterPayment.created_at < end,
        )
    )
    cash_in = sum(amount + tip for amount, tip in taken)
    sold = await db.execute(
        select(ProductSale.quantity, ProductSale.unit_price_minor).where(
            ProductSale.business_id == business.id,
            ProductSale.method == CounterMethod.CASH,
            ProductSale.created_at >= start,
            ProductSale.created_at < end,
        )
    )
    cash_in += sum(quantity * price for quantity, price in sold)
    cash_out = sum(
        await db.scalars(
            select(Expense.amount_minor).where(
                Expense.business_id == business.id,
                Expense.day == day,
                Expense.method == CounterMethod.CASH,
            )
        )
    )
    count = await db.scalar(
        select(CashCount).where(CashCount.business_id == business.id, CashCount.day == day)
    )
    opening = count.opening_minor if count else 0
    expected = opening + cash_in - cash_out
    return CashCountRead(
        day=day,
        currency=business.currency,
        opening_minor=opening,
        cash_in_minor=cash_in,
        cash_out_minor=cash_out,
        expected_minor=expected,
        counted_minor=count.counted_minor if count else None,
        difference_minor=count.counted_minor - expected if count else None,
        note=count.note if count else "",
        counted_at=count.updated_at if count else None,
    )


@router.get("/api/cash/count")
async def cash_count(user: CurrentUser, db: DbSession, day: date | None = None) -> CashCountRead:
    """The day's cash: what should be in the drawer and, once counted, what was there."""
    business = await db.get_one(Business, user.business_id)
    day = day or now().astimezone(ZoneInfo(business.timezone)).date()
    return await _count_read(db, business, day)


@router.put("/api/cash/count")
async def save_cash_count(
    body: CashCountUpdate, user: CurrentUser, db: DbSession, day: date | None = None
) -> CashCountRead:
    """Close the day's cash: the change it started with and what was counted. Counting again
    replaces it."""
    business = await db.get_one(Business, user.business_id)
    day = day or now().astimezone(ZoneInfo(business.timezone)).date()
    count = await db.scalar(
        select(CashCount)
        .where(CashCount.business_id == business.id, CashCount.day == day)
        .with_for_update()
    )
    if count is None:
        count = CashCount(business_id=business.id, day=day, counted_minor=body.counted_minor)
        db.add(count)
    count.opening_minor = body.opening_minor
    count.counted_minor = body.counted_minor
    count.note = body.note
    count.counted_by = user.id
    await db.flush()
    await db.refresh(count)
    await db.commit()
    return await _count_read(db, business, day)
