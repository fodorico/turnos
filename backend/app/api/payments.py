"""Where payment providers report deposits. The mock provider's page also lives here."""

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select

from app.auth import AppSettings, DbSession
from app.bookings import apply_payment
from app.models import Booking, Business, Payment, PaymentKind, PaymentStatus, Service
from app.payments import PaymentResult
from app.schemas import ErrorRead, MockPaymentRead, MockPaymentResult

router = APIRouter(prefix="/api/payments", tags=["payments"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}


async def _mock_payment(db: DbSession, settings: AppSettings, reference: str) -> Payment:
    if settings.payment_provider != "mock":
        raise HTTPException(status.HTTP_404_NOT_FOUND, "payment_not_found")
    payment = await db.scalar(
        select(Payment).where(Payment.reference == reference, Payment.provider == "mock")
    )
    if payment is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "payment_not_found")
    return payment


@router.get("/mock/{reference}", responses=NOT_FOUND)
async def get_mock_payment(reference: str, db: DbSession, settings: AppSettings) -> MockPaymentRead:
    """What the mock checkout page shows. Only while the mock provider is on."""
    payment = await _mock_payment(db, settings, reference)
    booking = await db.get_one(Booking, payment.booking_id)
    business = await db.get_one(Business, booking.business_id)
    service = await db.get_one(Service, booking.service_id)
    return MockPaymentRead(
        reference=payment.reference,
        business_name=business.name,
        service_name=service.name,
        amount_minor=payment.amount_minor,
        currency=payment.currency,
        status=payment.status,
        paid_in_full=booking.paid_in_full and payment.kind == PaymentKind.DEPOSIT,
        rest=payment.kind == PaymentKind.REST,
    )


@router.post("/mock/{reference}", responses=NOT_FOUND)
async def complete_mock_payment(
    reference: str, body: MockPaymentResult, db: DbSession, settings: AppSettings
) -> MockPaymentRead:
    """Approve or reject a mock payment, as a real provider's report would."""
    payment = await _mock_payment(db, settings, reference)
    await apply_payment(
        db,
        settings,
        PaymentResult(
            reference=reference,
            status=PaymentStatus.APPROVED if body.approved else PaymentStatus.REJECTED,
            amount_minor=payment.amount_minor,
            currency=payment.currency,
            provider_payment_id=f"mock-{reference}",
        ),
    )
    return await get_mock_payment(reference, db, settings)
