"""Who in the team did what in the panel."""

from datetime import datetime

from sqlalchemy.ext.asyncio import AsyncSession

from app.models import ActivityAction, ActivityEntry, Booking, User


async def log(
    db: AsyncSession,
    user: User,
    action: ActivityAction,
    at: datetime,
    booking: Booking | None = None,
    status: str = "",
    amount_minor: int | None = None,
    moved_to: datetime | None = None,
) -> None:
    """Note the action; it is saved with the rest of the request."""
    if booking is not None and booking.id is None:
        await db.flush()
    db.add(
        ActivityEntry(
            business_id=user.business_id,
            user_id=user.id,
            booking_id=booking.id if booking is not None else None,
            action=action,
            status=status,
            amount_minor=amount_minor,
            moved_to=moved_to,
            created_at=at,
        )
    )
