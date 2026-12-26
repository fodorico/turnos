"""Deposit payments, behind one interface so the provider can change without touching bookings.

The business charges with its own provider account: the customer pays there, and the provider
tells this API the outcome. This app never holds or moves the money."""

from dataclasses import dataclass
from datetime import datetime
from typing import Protocol

from app.config import Settings
from app.models import PaymentStatus


@dataclass(frozen=True)
class CheckoutRequest:
    reference: str
    title: str
    amount_minor: int
    currency: str
    # Where the customer lands after paying (or not), and where the provider reports payments.
    back_url: str
    notification_url: str
    expires_at: datetime


@dataclass(frozen=True)
class PaymentResult:
    reference: str
    status: PaymentStatus
    amount_minor: int
    currency: str
    provider_payment_id: str | None = None


class PaymentProvider(Protocol):
    name: str

    async def create_checkout(self, request: CheckoutRequest) -> str:
        """Start a checkout and return the URL where the customer pays."""
        ...


class MockPaymentProvider:
    """Charges nothing. Its checkout is a page of the booking web that approves or rejects the
    payment through POST /api/payments/mock/{reference}, as a real provider's report would."""

    name = "mock"

    def __init__(self, settings: Settings) -> None:
        self._web = settings.public_web_url.rstrip("/")

    async def create_checkout(self, request: CheckoutRequest) -> str:
        return f"{self._web}/pagar/{request.reference}"


def payment_provider(settings: Settings) -> PaymentProvider:
    if settings.payment_provider == "mock":
        return MockPaymentProvider(settings)
    # Mercado Pago comes in its own change, with the business's credentials.
    raise NotImplementedError(f"payment provider {settings.payment_provider}")
