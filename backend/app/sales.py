"""What customers bring to a booking besides money: a coupon, a session of a package they
bought, or a gift card's balance. All of it is sold or handed out by the business itself; this
app only keeps the count."""

from dataclasses import dataclass
from datetime import datetime
from zoneinfo import ZoneInfo

from fastapi import HTTPException, status
from sqlalchemy import func, or_, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import (
    Booking,
    BookingStatus,
    Business,
    Coupon,
    Customer,
    CustomerPackage,
    GiftCard,
    Package,
    Service,
)


@dataclass
class Credits:
    """What the customer brings to an online booking, already checked."""

    coupon: Coupon | None = None
    package: CustomerPackage | None = None
    gift_card: GiftCard | None = None


def normalize_code(code: str) -> str:
    return "".join(code.split()).upper()


async def find_coupon(
    db: AsyncSession, business: Business, code: str, service: Service, at: datetime
) -> Coupon:
    """The business's coupon with that code, if it can be used now for the service; 422
    invalid_coupon otherwise (unknown, off, past its date, used up or not for this service)."""
    coupon = await db.scalar(
        select(Coupon)
        .where(Coupon.business_id == business.id, Coupon.code == normalize_code(code))
        .with_for_update()
    )
    today = at.astimezone(ZoneInfo(business.timezone)).date()
    if (
        coupon is None
        or not coupon.is_active
        or (coupon.valid_until is not None and coupon.valid_until < today)
        or (coupon.max_uses is not None and coupon.uses >= coupon.max_uses)
        or (coupon.service_ids and service.id not in coupon.service_ids)
    ):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_coupon")
    if coupon.valid_from is not None and coupon.valid_from > today:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "coupon_not_started")
    return coupon


def check_coupon_terms(
    coupon: Coupon, business: Business, price_minor: int, starts_at: datetime | None
) -> None:
    """422 coupon_min_price when the booking's price is below the coupon's minimum; 422
    coupon_weekday when the booking's day isn't one the coupon is good for (without a time, only
    the price is checked)."""
    if coupon.min_price_minor and price_minor < coupon.min_price_minor:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "coupon_min_price")
    if coupon.weekdays and starts_at is not None:
        weekday = starts_at.astimezone(ZoneInfo(business.timezone)).weekday()
        if weekday not in coupon.weekdays:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "coupon_weekday")


async def check_coupon_for(db: AsyncSession, coupon: Coupon, customer: Customer) -> None:
    """422 coupon_used when the coupon is once per customer and the customer already used it;
    422 coupon_first_visit when it's for a first booking and the customer has one; 422
    coupon_tag when it's for customers with a tag they don't have."""
    if coupon.only_tag and coupon.only_tag not in customer.tags:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "coupon_tag")
    if coupon.max_uses_per_customer > 0:
        times = await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.customer_id == customer.id,
                Booking.coupon_code == coupon.code,
                Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
            )
        )
        if (times or 0) >= coupon.max_uses_per_customer:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "coupon_used")
    if not coupon.once_per_customer and not coupon.first_visit_only:
        return
    lasting = Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED))
    if coupon.once_per_customer:
        used = await db.scalar(
            select(Booking.id)
            .where(Booking.customer_id == customer.id, Booking.coupon_code == coupon.code, lasting)
            .limit(1)
        )
        if used is not None:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "coupon_used")
    if coupon.first_visit_only:
        earlier = await db.scalar(
            select(Booking.id).where(Booking.customer_id == customer.id, lasting).limit(1)
        )
        if earlier is not None:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "coupon_first_visit")


async def find_gift_card(
    db: AsyncSession, business: Business, code: str, at: datetime, service: Service | None = None
) -> GiftCard:
    """The business's gift card with that code and some balance left; 422 invalid_gift_card. With
    a service, 422 gift_card_service when the card pays only for other services."""
    card = await db.scalar(
        select(GiftCard)
        .where(GiftCard.business_id == business.id, GiftCard.code == normalize_code(code))
        .with_for_update()
    )
    today = at.astimezone(ZoneInfo(business.timezone)).date()
    if (
        card is None
        or not card.is_active
        or card.balance_minor <= 0
        or (card.expires_at is not None and card.expires_at < today)
    ):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_gift_card")
    if service is not None and card.service_ids and service.id not in card.service_ids:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "gift_card_service")
    return card


async def usable_package(
    db: AsyncSession, customer: Customer, service: Service, at: datetime
) -> CustomerPackage | None:
    """The customer's package that covers the service, with sessions left and not expired; the
    one that runs out first."""
    return await db.scalar(
        select(CustomerPackage)
        .join(Package, Package.id == CustomerPackage.package_id)
        .where(
            CustomerPackage.customer_id == customer.id,
            CustomerPackage.sessions_left > 0,
            CustomerPackage.expires_at > at,
            or_(
                func.cardinality(Package.service_ids) == 0,
                Package.service_ids.contains([service.id]),
            ),
        )
        .order_by(CustomerPackage.expires_at)
        .limit(1)
        .with_for_update(of=CustomerPackage)
    )


async def release_credits(db: AsyncSession, booking: Booking) -> None:
    """Give back what a booking that won't happen took: its package session, the gift card's
    amount, and the coupon's use. Done once: the booking stops holding them."""
    # Only money paid on top of the card and the credit is the business's to give back.
    money = booking.deposit_minor - booking.gift_card_minor - booking.credit_minor
    if booking.customer_package_id is not None:
        held = await db.get(CustomerPackage, booking.customer_package_id, with_for_update=True)
        if held is not None:
            held.sessions_left += 1
        booking.customer_package_id = None
    if booking.gift_card_id is not None and booking.gift_card_minor > 0:
        card = await db.get(GiftCard, booking.gift_card_id, with_for_update=True)
        if card is not None:
            card.balance_minor = min(
                card.amount_minor, card.balance_minor + booking.gift_card_minor
            )
        if money <= 0:
            booking.refund_due = False
        booking.gift_card_minor = 0
    if booking.credit_minor > 0:
        customer = await db.get(Customer, booking.customer_id, with_for_update=True)
        if customer is not None:
            customer.credit_minor += booking.credit_minor
        if money <= 0:
            booking.refund_due = False
        booking.credit_minor = 0
    if booking.coupon_code is not None:
        coupon = await db.scalar(
            select(Coupon)
            .where(Coupon.business_id == booking.business_id, Coupon.code == booking.coupon_code)
            .with_for_update()
        )
        if coupon is not None and coupon.uses > 0:
            coupon.uses -= 1
