"""The loyalty card: every `loyalty_visits` bookings a customer comes to earn the business's
reward, and the business marks it given."""

from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Booking, BookingStatus, Business, Customer


def card(business: Business, completed: int, rewards_used: int) -> tuple[int, bool]:
    """Stamps on the current card and whether a reward is waiting, from the visits they came to
    and the rewards they already got. No card: (0, False)."""
    if business.loyalty_visits <= 0:
        return 0, False
    stamps = max(0, completed - rewards_used * business.loyalty_visits)
    return stamps, stamps >= business.loyalty_visits


async def completed_visits(db: AsyncSession, customer: Customer) -> int:
    return int(
        await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.customer_id == customer.id, Booking.status == BookingStatus.COMPLETED
            )
        )
        or 0
    )
