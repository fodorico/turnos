"""A booking's receipt (comprobante): what it is, what it costs and what was paid."""

from datetime import datetime

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import (
    Booking,
    Business,
    CounterPayment,
    Customer,
    Payment,
    PaymentStatus,
    Resource,
    Service,
)
from app.schemas import ReceiptLine, ReceiptPayment, ReceiptRead


def receipt_number(business: Business, booking: Booking) -> str:
    """The same for a booking every time: the business and the booking, e.g. 12-000345."""
    return f"{business.id}-{booking.id:06d}"


async def receipt(db: AsyncSession, booking: Booking, at: datetime) -> ReceiptRead:
    business = await db.get_one(Business, booking.business_id)
    service = await db.get_one(Service, booking.service_id)
    resource = await db.get_one(Resource, booking.resource_id)
    customer = await db.get_one(Customer, booking.customer_id)
    paid = list(
        await db.scalars(
            select(Payment)
            .where(Payment.booking_id == booking.id, Payment.status == PaymentStatus.APPROVED)
            .order_by(Payment.updated_at)
        )
    )
    seats = booking.seats
    extras_minor = sum(int(str(item["price_minor"])) for item in booking.extras) * seats
    # What the service itself cost, before extras, the price rule and a coupon.
    base = booking.price_minor + booking.discount_minor - booking.adjustment_minor - extras_minor
    people = f" ({seats} personas)" if seats > 1 else ""
    lines = [ReceiptLine(label=f"{service.name}{people}", amount_minor=base)]
    lines += [
        ReceiptLine(
            label=f"{item['name']}{people}", amount_minor=int(str(item["price_minor"])) * seats
        )
        for item in booking.extras
    ]
    if booking.adjustment_minor:
        lines.append(ReceiptLine(label="Precio por horario", amount_minor=booking.adjustment_minor))
    if booking.discount_minor:
        label = f"Cupón {booking.coupon_code}" if booking.coupon_code else "Descuento"
        lines.append(ReceiptLine(label=label, amount_minor=-booking.discount_minor))
    paid_online = sum(payment.amount_minor for payment in paid)
    here = list(
        await db.scalars(
            select(CounterPayment)
            .where(CounterPayment.booking_id == booking.id)
            .order_by(CounterPayment.created_at, CounterPayment.id)
        )
    )
    paid_here = sum(item.amount_minor for item in here)
    package = booking.customer_package_id is not None
    due = (
        0
        if package
        else max(
            0,
            booking.price_minor
            - paid_online
            - booking.gift_card_minor
            - booking.credit_minor
            - paid_here,
        )
    )
    return ReceiptRead(
        number=receipt_number(business, booking),
        issued_at=at,
        business_name=business.name,
        business_address=business.address,
        business_phone=business.phone,
        business_tax_id=business.tax_id,
        tax_percent=business.tax_percent,
        # The tax inside a price that includes it: price - price / (1 + rate).
        tax_minor=round(booking.price_minor * business.tax_percent / (100 + business.tax_percent))
        if business.tax_percent > 0
        else 0,
        code=booking.code,
        customer_name=customer.full_name,
        customer_phone=customer.phone,
        service_name=service.name,
        resource_name=resource.name,
        starts_at=booking.starts_at,
        ends_at=booking.ends_at,
        timezone=business.timezone,
        status=booking.status,
        seats=seats,
        currency=booking.currency,
        lines=lines,
        price_minor=booking.price_minor,
        paid_online_minor=paid_online,
        gift_card_minor=booking.gift_card_minor,
        credit_minor=booking.credit_minor,
        paid_here_minor=paid_here,
        tips_minor=sum(item.tip_minor for item in here),
        paid_with_package=package,
        due_minor=due,
        refund_due=booking.refund_due,
        payments=[
            ReceiptPayment(
                paid_at=payment.updated_at,
                amount_minor=payment.amount_minor,
                provider=payment.provider,
            )
            for payment in paid
        ]
        + [
            ReceiptPayment(
                paid_at=item.created_at,
                amount_minor=item.amount_minor,
                provider=item.method.value,
            )
            for item in here
            if item.amount_minor
        ],
    )
