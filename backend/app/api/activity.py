"""The team's activity in the panel, for the owner."""

from datetime import date, datetime, time, timedelta
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, status
from sqlalchemy import select
from sqlalchemy.orm import aliased

from app.auth import DbSession, OwnerUser
from app.models import ActivityEntry, Booking, Business, Customer, Service, User
from app.schemas import ActivityRead, ErrorRead

router = APIRouter(tags=["activity"])


@router.get("/api/activity", responses={403: {"model": ErrorRead}, 422: {"model": ErrorRead}})
async def list_activity(
    user: OwnerUser,
    db: DbSession,
    from_: Annotated[date, Query(alias="from")],
    to: Annotated[date, Query()],
) -> list[ActivityRead]:
    """What the team did in the panel between two local dates, both included (at most 31
    days), newest first, 500 at most."""
    if to < from_ or (to - from_).days > 31:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_range")
    business = await db.get_one(Business, user.business_id)
    tz = ZoneInfo(business.timezone)
    start = datetime.combine(from_, time(), tzinfo=tz)
    end = datetime.combine(to + timedelta(days=1), time(), tzinfo=tz)
    who = aliased(User)
    rows = await db.execute(
        select(ActivityEntry, who.full_name, Booking, Customer.full_name, Service.name)
        .outerjoin(who, who.id == ActivityEntry.user_id)
        .outerjoin(Booking, Booking.id == ActivityEntry.booking_id)
        .outerjoin(Customer, Customer.id == Booking.customer_id)
        .outerjoin(Service, Service.id == Booking.service_id)
        .where(
            ActivityEntry.business_id == business.id,
            ActivityEntry.created_at >= start,
            ActivityEntry.created_at < end,
        )
        .order_by(ActivityEntry.created_at.desc(), ActivityEntry.id.desc())
        .limit(500)
    )
    return [
        ActivityRead(
            id=entry.id,
            at=entry.created_at,
            action=entry.action.value,
            user_name=user_name or "",
            booking_id=entry.booking_id,
            customer_name=customer_name or "",
            service_name=service_name or "",
            booking_starts_at=booking.starts_at if booking is not None else None,
            status=entry.status,
            amount_minor=entry.amount_minor,
            moved_to=entry.moved_to,
        )
        for entry, user_name, booking, customer_name, service_name in rows
    ]
