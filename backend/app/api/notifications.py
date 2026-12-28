"""The outbox: every message the app sent, or would send, to the business's customers."""

from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select

from app.api.toolbox import win_back
from app.auth import CurrentUser, DbSession
from app.bookings import now
from app.club import renew_memberships
from app.models import Booking, Business, Customer, Notification, Resource, Service, WaitlistEntry
from app.notify import notification_status, refresh_birthdays
from app.schemas import ErrorRead, NotificationRead, WaitlistRead

router = APIRouter(tags=["messages"])


@router.get("/api/notifications")
async def list_notifications(
    user: CurrentUser,
    db: DbSession,
    booking_id: int | None = None,
    customer_id: int | None = None,
) -> list[NotificationRead]:
    """The last 200 messages, newest first; `booking_id` keeps one booking's and `customer_id`
    one customer's. Reading the
    outbox queues the next birthday greetings that are due (there's no scheduler yet)."""
    at = now()
    business = await db.get_one(Business, user.business_id)
    await refresh_birthdays(db, business, at)
    await renew_memberships(db, business, at)
    await win_back(db, business, at)
    await db.commit()
    query = (
        select(Notification, Customer.full_name, Booking)
        .join(Customer, Customer.id == Notification.customer_id)
        .outerjoin(Booking, Booking.id == Notification.booking_id)
        .where(Notification.business_id == user.business_id)
        .order_by(Notification.send_at.desc(), Notification.id.desc())
        .limit(200)
    )
    if booking_id is not None:
        query = query.where(Notification.booking_id == booking_id)
    if customer_id is not None:
        query = query.where(Notification.customer_id == customer_id)
    return [
        NotificationRead(
            id=notification.id,
            kind=notification.kind,
            channel=notification.channel,
            to=notification.to,
            customer_name=name,
            booking_id=notification.booking_id,
            body=notification.body,
            send_at=notification.send_at,
            status=notification_status(notification, booking, at),
        )
        for notification, name, booking in (await db.execute(query)).all()
    ]


@router.post(
    "/api/notifications/{notification_id}/cancel",
    responses={404: {"model": ErrorRead}, 409: {"model": ErrorRead}},
)
async def cancel_notification(
    notification_id: int, user: CurrentUser, db: DbSession
) -> NotificationRead:
    """Stop a message that hasn't gone out yet (409 already_sent otherwise)."""
    at = now()
    row = (
        await db.execute(
            select(Notification, Customer.full_name, Booking)
            .join(Customer, Customer.id == Notification.customer_id)
            .outerjoin(Booking, Booking.id == Notification.booking_id)
            .where(
                Notification.id == notification_id,
                Notification.business_id == user.business_id,
            )
            .with_for_update(of=Notification)
        )
    ).one_or_none()
    if row is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "notification_not_found")
    notification, name, booking = row
    if notification_status(notification, booking, at) != "scheduled":
        raise HTTPException(status.HTTP_409_CONFLICT, "already_sent")
    notification.cancelled = True
    await db.commit()
    return NotificationRead(
        id=notification.id,
        kind=notification.kind,
        channel=notification.channel,
        to=notification.to,
        customer_name=name,
        booking_id=notification.booking_id,
        body=notification.body,
        send_at=notification.send_at,
        status="cancelled",
    )


@router.get("/api/waitlist")
async def list_waitlist(user: CurrentUser, db: DbSession) -> list[WaitlistRead]:
    """Who waits for a time, from today on, by day."""
    business = await db.get_one(Business, user.business_id)
    business_today = now().astimezone(ZoneInfo(business.timezone)).date()
    rows = await db.execute(
        select(WaitlistEntry, Service.name, Customer.full_name, Customer.phone)
        .join(Service, Service.id == WaitlistEntry.service_id)
        .join(Customer, Customer.id == WaitlistEntry.customer_id)
        .where(
            WaitlistEntry.business_id == user.business_id,
            WaitlistEntry.day >= business_today,
        )
        .order_by(WaitlistEntry.day, WaitlistEntry.created_at)
        .limit(500)
    )
    names = dict(
        (
            await db.execute(
                select(Resource.id, Resource.name).where(Resource.business_id == user.business_id)
            )
        ).all()
    )
    return [
        WaitlistRead(
            id=entry.id,
            service_id=entry.service_id,
            service_name=service_name,
            day=entry.day,
            customer_name=name,
            customer_phone=phone,
            notified_at=entry.notified_at,
            created_at=entry.created_at,
            part_of_day=entry.part_of_day,
            request=entry.request,
            note=entry.note,
            booking_id=entry.booking_id,
            resource_id=entry.resource_id,
            resource_name=names.get(entry.resource_id or 0, ""),
            from_hour=entry.from_hour,
            until_hour=entry.until_hour,
        )
        for entry, service_name, name, phone in rows.all()
    ]


@router.delete(
    "/api/waitlist/{entry_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    responses={404: {"model": ErrorRead}},
)
async def delete_waitlist_entry(entry_id: int, user: CurrentUser, db: DbSession) -> None:
    entry = await db.scalar(
        select(WaitlistEntry).where(
            WaitlistEntry.id == entry_id, WaitlistEntry.business_id == user.business_id
        )
    )
    if entry is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "waitlist_entry_not_found")
    await db.delete(entry)
    await db.commit()
