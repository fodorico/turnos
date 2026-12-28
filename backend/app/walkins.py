"""The walk-in line's order: preferential first, then as the team arranged it, then who came
first. Each entry keeps a `sort_key` so moving someone up or down sticks."""

import math
import secrets
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo

from fastapi import HTTPException, status
from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.availability import day_bounds
from app.bookings import now
from app.models import Business, Customer, QueueEntry, QueueStatus, Resource
from app.notify import staff_message
from app.security import hash_token


async def today_entries(db: AsyncSession, business: Business) -> list[QueueEntry]:
    """Today's whole line in its order, after taking off those called who didn't show up in
    the business's tolerance."""
    at = now()
    tz = ZoneInfo(business.timezone)
    start, end = day_bounds(at.astimezone(tz).date(), tz)
    rows = list(
        await db.scalars(
            select(QueueEntry).where(
                QueueEntry.business_id == business.id,
                QueueEntry.created_at >= start,
                QueueEntry.created_at < end,
            )
        )
    )
    if business.queue_tolerance_minutes > 0:
        late = at - timedelta(minutes=business.queue_tolerance_minutes)
        for entry in rows:
            if entry.status == QueueStatus.CALLED and entry.called_at and entry.called_at < late:
                entry.status = QueueStatus.LEFT
    return sorted(rows, key=lambda e: (e.sort_key or e.id * 10, e.id))


async def arrange(db: AsyncSession, business: Business) -> list[QueueEntry]:
    """Today's waiting and called entries in order, numbered again 10, 20, 30."""
    entries = [
        e
        for e in await today_entries(db, business)
        if e.status in (QueueStatus.WAITING, QueueStatus.CALLED)
    ]
    for index, entry in enumerate(entries, start=1):
        entry.sort_key = index * 10
    return entries


async def wait_minutes(db: AsyncSession, business: Business, ahead: int) -> int:
    """About how long until someone's turn: the people ahead times the minutes each takes,
    shared among the professionals working."""
    chairs = (
        await db.scalar(
            select(func.count(Resource.id)).where(
                Resource.business_id == business.id, Resource.is_active.is_(True)
            )
        )
        or 1
    )
    return math.ceil(ahead * business.queue_minutes_each / max(1, chairs))


def _check_open(business: Business, at: datetime, people: int) -> None:
    """409 queue_off, queue_closed (closed for today), queue_late (past its last time) or
    queue_full."""
    if not business.queue_enabled:
        raise HTTPException(status.HTTP_409_CONFLICT, "queue_off")
    local = at.astimezone(ZoneInfo(business.timezone))
    if business.queue_closed_on == local.date():
        raise HTTPException(status.HTTP_409_CONFLICT, "queue_closed")
    if business.queue_until and f"{local:%H:%M}" > business.queue_until:
        raise HTTPException(status.HTTP_409_CONFLICT, "queue_late")
    if business.queue_max and people >= business.queue_max:
        raise HTTPException(status.HTTP_409_CONFLICT, "queue_full")


async def new_entry(
    db: AsyncSession,
    business: Business,
    name: str,
    phone: str,
    preferential: bool,
    check: bool = False,
) -> tuple[QueueEntry, str]:
    """Add someone to today's line, with their number for the day; preferential ones go after
    the other preferential ones and before everyone else. With a phone they're kept as a
    customer. `check` holds the business's limits (from the public page)."""
    at = now()
    entries = await arrange(db, business)
    if check:
        _check_open(business, at, len([e for e in entries if e.status == QueueStatus.WAITING]))
    tz = ZoneInfo(business.timezone)
    start, end = day_bounds(at.astimezone(tz).date(), tz)
    number = (
        await db.scalar(
            select(func.count(QueueEntry.id)).where(
                QueueEntry.business_id == business.id,
                QueueEntry.created_at >= start,
                QueueEntry.created_at < end,
            )
        )
        or 0
    ) + 1
    customer_id = None
    if phone:
        customer = await db.scalar(
            select(Customer).where(Customer.business_id == business.id, Customer.phone == phone)
        )
        if customer is None:
            customer = Customer(business_id=business.id, full_name=name, phone=phone)
            db.add(customer)
            await db.flush()
        customer_id = customer.id
    token = secrets.token_urlsafe(18)
    entry = QueueEntry(
        business_id=business.id,
        name=name,
        phone=phone,
        token_hash=hash_token(token),
        preferential=preferential,
        number=number,
        customer_id=customer_id,
    )
    db.add(entry)
    await db.flush()
    if preferential:
        place = next(
            (
                i
                for i, e in enumerate(entries)
                if e.status == QueueStatus.WAITING and not e.preferential
            ),
            len(entries),
        )
    else:
        place = len(entries)
    entries.insert(place, entry)
    for index, item in enumerate(entries, start=1):
        item.sort_key = index * 10
    return entry, token


async def waiting_ahead(db: AsyncSession, business: Business, entry: QueueEntry) -> int:
    waiting = [e for e in await today_entries(db, business) if e.status == QueueStatus.WAITING]
    for index, item in enumerate(waiting):
        if item.id == entry.id:
            return index
    return 0


async def move(db: AsyncSession, business: Business, entry: QueueEntry, step: int) -> None:
    """Move someone waiting one place up (-1) or down (1) among those waiting."""
    entries = await arrange(db, business)
    waiting = [e for e in entries if e.status == QueueStatus.WAITING]
    index = next((i for i, e in enumerate(waiting) if e.id == entry.id), None)
    if index is None:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_waiting")
    other = index + step
    if 0 <= other < len(waiting):
        a, b = waiting[index], waiting[other]
        a.sort_key, b.sort_key = b.sort_key, a.sort_key


async def notify_next(db: AsyncSession, business: Business) -> None:
    """Whoever has one person ahead hears it's almost their turn (simulated), once."""
    waiting = [e for e in await today_entries(db, business) if e.status == QueueStatus.WAITING]
    if len(waiting) < 2:
        return
    entry = waiting[1]
    if entry.next_notice_sent or not entry.phone:
        return
    entry.next_notice_sent = True
    await staff_message(
        db,
        business,
        "queue_next",
        entry.phone,
        f"Hola {entry.name.split()[0]}, falta una persona para tu turno en {business.name}. "
        "Acercate.",
    )
