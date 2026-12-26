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
    return coupon


async def find_gift_card(db: AsyncSession, business: Business, code: str, at: datetime) -> GiftCard:
    """The business's gift card with that code and some balance left; 422 invalid_gift_card."""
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
        # Only money paid on top of the card is the business's to give back.
        if booking.deposit_minor - booking.gift_card_minor <= 0:
            booking.refund_due = False
        booking.gift_card_minor = 0
    if booking.coupon_code is not None:
        coupon = await db.scalar(
            select(Coupon)
            .where(Coupon.business_id == booking.business_id, Coupon.code == booking.coupon_code)
            .with_for_update()
        )
        if coupon is not None and coupon.uses > 0:
            coupon.uses -= 1
