from typing import Annotated

from fastapi import Depends, Request

from app.payments import PaymentProvider


def get_payment_provider(request: Request) -> PaymentProvider:
    provider: PaymentProvider = request.app.state.payments
    return provider


Payments = Annotated[PaymentProvider, Depends(get_payment_provider)]
