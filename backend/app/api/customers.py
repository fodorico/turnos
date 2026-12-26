"""The business's customers: who they are, what they booked and the business's notes on them."""

from typing import Any

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import Select, case, func, or_, select
from sqlalchemy.orm import selectinload

from app.auth import CurrentUser, DbSession
from app.models import Booking, BookingStatus, Customer
from app.schemas import BookingRead, CustomerDetail, CustomerRead, CustomerUpdate, ErrorRead

router = APIRouter(prefix="/api/customers", tags=["customers"])


def _stats() -> Select[Customer, int, int, int, int, Any, Any]:
    completed = Booking.status == BookingStatus.COMPLETED
    return (
        select(
            Customer,
            func.count(Booking.id),
            func.count(case((completed, 1))),
            func.count(case((Booking.status == BookingStatus.NO_SHOW, 1))),
            func.count(case((Booking.status == BookingStatus.CANCELLED, 1))),
            func.coalesce(func.sum(case((completed, Booking.price_minor))), 0),
            func.max(case((completed, Booking.starts_at))),
        )
        .outerjoin(Booking, Booking.customer_id == Customer.id)
        .group_by(Customer.id)
    )


def _read(row: Any) -> CustomerRead:
    customer, bookings, completed, no_shows, cancelled, spent, last_visit = row
    return CustomerRead(
        id=customer.id,
        full_name=customer.full_name,
        phone=customer.phone,
        email=customer.email,
        notes=customer.notes,
        tags=list(customer.tags),
        blocked=customer.blocked,
        trusted=customer.trusted,
        bookings=bookings,
        completed=completed,
        no_shows=no_shows,
        cancelled=cancelled,
        spent_minor=int(spent),
        last_visit=last_visit,
    )


@router.get("")
async def list_customers(
    user: CurrentUser, db: DbSession, search: str | None = None, tag: str | None = None
) -> list[CustomerRead]:
    """The business's customers, by name; `search` matches name, phone or email, `tag` one tag."""
    query = _stats().where(Customer.business_id == user.business_id).order_by(Customer.full_name)
    if search:
        pattern = f"%{search.strip()}%"
        query = query.where(
            or_(
                Customer.full_name.ilike(pattern),
                Customer.phone.ilike(pattern),
                Customer.email.ilike(pattern),
            )
        )
    if tag:
        query = query.where(Customer.tags.contains([tag]))
    return [_read(row) for row in (await db.execute(query.limit(500))).all()]


async def _detail(db: DbSession, business_id: int, customer_id: int) -> CustomerDetail:
    row = (
        await db.execute(
            _stats().where(Customer.id == customer_id, Customer.business_id == business_id)
        )
    ).one_or_none()
    if row is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    history = await db.scalars(
        select(Booking)
        .where(Booking.customer_id == customer_id, Booking.business_id == business_id)
        .options(
            selectinload(Booking.service),
            selectinload(Booking.resource),
            selectinload(Booking.customer),
        )
        .order_by(Booking.starts_at.desc())
        .limit(100)
    )
    return CustomerDetail(
        **_read(row).model_dump(), history=[BookingRead.model_validate(b) for b in history]
    )


@router.get("/{customer_id}", responses={404: {"model": ErrorRead}})
async def get_customer(customer_id: int, user: CurrentUser, db: DbSession) -> CustomerDetail:
    """A customer with their last 100 bookings, newest first."""
    return await _detail(db, user.business_id, customer_id)


@router.patch("/{customer_id}", responses={404: {"model": ErrorRead}})
async def update_customer(
    customer_id: int, body: CustomerUpdate, user: CurrentUser, db: DbSession
) -> CustomerDetail:
    """Notes, tags, and whether they're blocked from booking online or trusted to book without a
    deposit."""
    business_id = user.business_id
    customer = await db.scalar(
        select(Customer).where(Customer.id == customer_id, Customer.business_id == business_id)
    )
    if customer is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    for field, value in body.model_dump(exclude_unset=True, exclude_none=True).items():
        # The same tag twice counts once, in the order given.
        setattr(customer, field, list(dict.fromkeys(value)) if field == "tags" else value)
    await db.commit()
    db.expire_all()
    return await _detail(db, business_id, customer_id)
