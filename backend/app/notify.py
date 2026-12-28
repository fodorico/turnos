"""Messages to customers about their bookings, and the waitlist.

No messaging provider is connected yet (WhatsApp, SMS or email): messages go to an outbox, count
as sent (simulated) once their time comes, and the business reads them in the panel. Plugging a
provider in later means sending what's due instead of only showing it."""

from datetime import date, datetime, time, timedelta
from urllib.parse import quote
from zoneinfo import ZoneInfo

from sqlalchemy import func, select, update
from sqlalchemy.ext.asyncio import AsyncSession

from app.club import add_charge, cancel_fee, use_supplies, waive_booking_charge
from app.config import Settings
from app.loyalty import card, completed_visits
from app.models import (
    ACTIVE_STATUSES,
    Booking,
    BookingStatus,
    Business,
    ChargeKind,
    Customer,
    CustomerCharge,
    Membership,
    Notification,
    NotificationKind,
    Resource,
    Service,
    StaffMessage,
    WaitlistEntry,
)
from app.sales import release_credits

WEEKDAYS = ("lun", "mar", "mié", "jue", "vie", "sáb", "dom")


def called(customer: Customer) -> str:
    """How messages greet a customer: what they like to be called, or their name."""
    return customer.preferred_name or customer.full_name


def map_link(address: str) -> str:
    """A link that opens the address on a map."""
    return f"https://www.google.com/maps/search/?api=1&query={quote(address)}"


def first_called(customer: Customer) -> str:
    """For a short greeting: what they like to be called, or their first name."""
    words = customer.full_name.split()
    return customer.preferred_name or (words[0] if words else "")


def when(business: Business, at: datetime) -> str:
    """ "mar 2/3 09:30", in the business's time zone."""
    local = at.astimezone(ZoneInfo(business.timezone))
    return f"{WEEKDAYS[local.weekday()]} {local.day}/{local.month} {local:%H:%M}"


def manage_url(settings: Settings, token: str) -> str:
    return f"{settings.public_web_url.rstrip('/')}/turno/{token}"


def page_url(settings: Settings, business: Business) -> str:
    return f"{settings.public_web_url.rstrip('/')}/{business.slug}"


# Messages that can wait for the morning; confirmations and changes go out at once.
QUIET_KINDS = frozenset(
    {
        NotificationKind.REMINDER,
        NotificationKind.REVIEW_REQUEST,
        NotificationKind.REBOOK,
        NotificationKind.BIRTHDAY,
        NotificationKind.CAMPAIGN,
        NotificationKind.FOLLOWUP,
    }
)


def outside_quiet_hours(
    business: Business, send_at: datetime, deadline: datetime | None = None
) -> datetime:
    """When a message due at `send_at` goes out: at the end of the business's quiet hours if it
    falls in them, or, when that would be at or after `deadline` (a reminder's booking), just
    before the quiet hours start the evening before."""
    start, end = business.quiet_from, business.quiet_until
    if start == end:
        return send_at
    tz = ZoneInfo(business.timezone)
    local = send_at.astimezone(tz)
    hour = local.hour
    quiet = (hour >= start or hour < end) if start > end else (start <= hour < end)
    if not quiet:
        return send_at
    after = local.replace(hour=end, minute=0, second=0, microsecond=0)
    if after <= local:
        after += timedelta(days=1)
    if deadline is None or after < deadline:
        return after
    before = local.replace(hour=start, minute=0, second=0, microsecond=0)
    if before > local:
        before -= timedelta(days=1)
    return before - timedelta(minutes=30)


async def queue(
    db: AsyncSession,
    business: Business,
    customer: Customer,
    kind: NotificationKind,
    body: str,
    send_at: datetime,
    booking: Booking | None = None,
    to: str = "",
) -> Notification:
    if business.message_signature:
        body = f"{body}\n{business.message_signature}"[:1000]
    if kind in QUIET_KINDS:
        send_at = outside_quiet_hours(
            business,
            send_at,
            booking.starts_at if booking and kind == NotificationKind.REMINDER else None,
        )
    notification = Notification(
        business_id=business.id,
        customer_id=customer.id,
        booking_id=booking.id if booking else None,
        kind=kind,
        to=to or customer.phone,
        body=body,
        send_at=send_at,
        # A customer who asked not to get messages: it stays in the outbox, not sent.
        muted=customer.no_messages,
    )
    db.add(notification)
    await db.flush()
    return notification


async def cancel_reminders(db: AsyncSession, booking: Booking, at: datetime) -> None:
    await db.execute(
        update(Notification)
        .where(
            Notification.booking_id == booking.id,
            Notification.kind == NotificationKind.REMINDER,
            Notification.send_at > at,
            Notification.cancelled.is_(False),
        )
        .values(cancelled=True)
    )


async def schedule_reminder(
    db: AsyncSession, business: Business, booking: Booking, at: datetime
) -> None:
    """The reminder for the booking's current time, replacing one not yet sent."""
    await cancel_reminders(db, booking, at)
    service = await db.get_one(Service, booking.service_id)
    # A service's own hours win over the business's.
    hours = service.reminder_hours or business.reminder_hours
    if hours <= 0:
        return
    send_at = booking.starts_at - timedelta(hours=hours)
    if send_at <= at:
        return
    customer = await db.get_one(Customer, booking.customer_id)
    body = (
        f"Hola {called(customer)}, te recordamos tu turno de {service.name} en "
        f"{business.name}: {when(business, booking.starts_at)}. Si no podés venir, cancelalo "
        f"o confirmá que venís con el link de tu reserva."
    )
    if booking.code:
        body += f" Tu código: {booking.code}."
    # When it can still be cancelled or moved after the reminder, say until when.
    hours_to_change = (
        service.cancel_until_hours
        if service.cancel_until_hours is not None
        else business.cancel_until_hours
    )
    deadline = booking.starts_at - timedelta(hours=hours_to_change)
    if deadline > send_at:
        body += f" Podés cancelarlo o cambiarlo hasta el {when(business, deadline)}."
    if service.customer_note:
        body += f" Tené en cuenta: {service.customer_note}"
    if business.reminder_message:
        body += f" {business.reminder_message}"
    from app.api.growth import location_line, location_of

    body += await location_line(db, booking)
    place = await location_of(db, booking.resource_id)
    address = place.address if place is not None and place.address else business.address
    if business.map_in_reminder and address:
        body += f" Cómo llegar: {map_link(address)}"
    await queue(db, business, customer, NotificationKind.REMINDER, body, send_at, booking)
    if booking.attendee_phone and booking.attendee_name:
        # Who the booking is for gets their own reminder.
        for_them = (
            f"Hola {booking.attendee_name.split()[0]}, {called(customer)} te reservó un turno de "
            f"{service.name} en {business.name}: {when(business, booking.starts_at)}."
        )
        if service.customer_note:
            for_them += f" Tené en cuenta: {service.customer_note}"
        await queue(
            db,
            business,
            customer,
            NotificationKind.REMINDER,
            for_them,
            send_at,
            booking,
            to=booking.attendee_phone,
        )
    second = business.second_reminder_hours
    if second > 0 and second != hours:
        again_at = booking.starts_at - timedelta(hours=second)
        if again_at > at:
            again = (
                f"Hola {called(customer)}, en {second} h es tu turno de {service.name} en "
                f"{business.name}: {when(business, booking.starts_at)}. ¡Te esperamos!"
            )
            await queue(db, business, customer, NotificationKind.REMINDER, again, again_at, booking)


# A deposit reminder goes out this long before the hold ends, when the hold leaves room for it.
DEPOSIT_REMINDER_BEFORE = timedelta(minutes=10)


async def schedule_deposit_reminder(
    db: AsyncSession,
    business: Business,
    customer: Customer,
    service: Service,
    booking: Booking,
    at: datetime,
    link: str,
) -> None:
    """A heads-up shortly before an unpaid deposit frees the time. Holds too short to leave
    room for it get none."""
    if booking.hold_expires_at is None:
        return
    send_at = booking.hold_expires_at - DEPOSIT_REMINDER_BEFORE
    if send_at - at < DEPOSIT_REMINDER_BEFORE:
        return
    until = booking.hold_expires_at.astimezone(ZoneInfo(business.timezone))
    body = (
        f"Hola {called(customer)}, tu turno de {service.name} en {business.name} sigue "
        f"reservado hasta las {until:%H:%M}. Si no se paga la seña antes, el horario se "
        f"libera.{link}"
    )
    await queue(db, business, customer, NotificationKind.DEPOSIT_REMINDER, body, send_at, booking)


async def cancel_deposit_reminders(db: AsyncSession, booking: Booking, at: datetime) -> None:
    await db.execute(
        update(Notification)
        .where(
            Notification.booking_id == booking.id,
            Notification.kind == NotificationKind.DEPOSIT_REMINDER,
            Notification.send_at > at,
            Notification.cancelled.is_(False),
        )
        .values(cancelled=True)
    )


async def schedule_rebook(
    db: AsyncSession,
    settings: Settings,
    business: Business,
    customer: Customer,
    service: Service,
    booking: Booking,
    at: datetime,
) -> None:
    """An invitation to book again, the service's days after the visit, for customers who accept
    promotions. Booking again before it goes out cancels it."""
    if service.rebook_days <= 0 or not customer.accepts_marketing:
        return
    send_at = max(at, booking.ends_at) + timedelta(days=service.rebook_days)
    body = (
        f"Hola {called(customer)}, ya pasaron {service.rebook_days} días desde tu "
        f"{service.name} en {business.name}. Si querés repetir, reservá acá: "
        f"{page_url(settings, business)}"
    )
    await queue(db, business, customer, NotificationKind.REBOOK, body, send_at, booking)


async def cancel_rebook(
    db: AsyncSession,
    *,
    at: datetime,
    booking: Booking | None = None,
    customer: Customer | None = None,
) -> None:
    """Take back invitations to book again not yet sent: one booking's, or all of a customer's."""
    query = update(Notification).where(
        Notification.kind == NotificationKind.REBOOK,
        Notification.send_at > at,
        Notification.cancelled.is_(False),
    )
    if booking is not None:
        query = query.where(Notification.booking_id == booking.id)
    if customer is not None:
        query = query.where(Notification.customer_id == customer.id)
    await db.execute(query.values(cancelled=True))


async def offer_freed_time(
    db: AsyncSession,
    settings: Settings,
    business: Business,
    service_id: int,
    starts_at: datetime,
    at: datetime,
    resource_id: int | None = None,
) -> None:
    """Tell whoever waits for that service on that day that a time may be free, unless they
    asked for another professional or other hours."""
    day = starts_at.astimezone(ZoneInfo(business.timezone)).date()
    waiting = await db.scalars(
        select(WaitlistEntry).where(
            WaitlistEntry.business_id == business.id,
            WaitlistEntry.service_id == service_id,
            WaitlistEntry.day == day,
            WaitlistEntry.notified_at.is_(None),
            WaitlistEntry.request.is_(False),
            WaitlistEntry.booking_id.is_(None),
        )
    )
    service = await db.get_one(Service, service_id)
    hour = starts_at.astimezone(ZoneInfo(business.timezone)).hour
    part = "morning" if hour < 13 else "afternoon"
    entries = [
        e
        for e in waiting
        if not (e.part_of_day and e.part_of_day != part)
        and not (e.resource_id and resource_id and e.resource_id != resource_id)
        and not (e.from_hour is not None and hour < e.from_hour)
        and not (e.until_hour is not None and hour >= e.until_hour)
    ]
    # Members hear first; everyone else 15 minutes later, when a member was told.
    members = set(
        await db.scalars(
            select(Membership.customer_id).where(
                Membership.customer_id.in_([e.customer_id for e in entries]),
                Membership.ended_at.is_(None),
                Membership.paused_at.is_(None),
            )
        )
    )
    later = at + timedelta(minutes=15) if members else at
    for entry in entries:
        # Someone who'd rather come at another part of the day keeps waiting (left out above).
        customer = await db.get_one(Customer, entry.customer_id)
        body = (
            f"Hola {called(customer)}, se liberó un horario de {service.name} en "
            f"{business.name} para el {when(business, starts_at)}. Reservalo en "
            f"{page_url(settings, business)} antes de que lo tome otro."
        )
        send_at = at if entry.customer_id in members else later
        await queue(db, business, customer, NotificationKind.WAITLIST, body, send_at)
        entry.notified_at = at
    if starts_at <= at:
        return
    # Whoever wants an earlier time than their own booking of the service.
    earlier = await db.execute(
        select(WaitlistEntry, Booking)
        .join(Booking, Booking.id == WaitlistEntry.booking_id)
        .where(
            WaitlistEntry.business_id == business.id,
            WaitlistEntry.service_id == service_id,
            WaitlistEntry.notified_at.is_(None),
            Booking.starts_at > starts_at,
            Booking.status.in_(ACTIVE_STATUSES),
        )
    )
    for entry, theirs in earlier.all():
        customer = await db.get_one(Customer, entry.customer_id)
        body = (
            f"Hola {called(customer)}, se liberó un horario de {service.name} en "
            f"{business.name} antes que tu turno: {when(business, starts_at)}. Si lo querés, "
            f"movelo desde el link de tu reserva (tu turno sigue el "
            f"{when(business, theirs.starts_at)})."
        )
        await queue(db, business, customer, NotificationKind.WAITLIST, body, at, theirs)
        entry.notified_at = at


async def booking_changed(
    db: AsyncSession,
    settings: Settings,
    booking: Booking,
    before: BookingStatus | None,
    at: datetime,
    *,
    token: str | None = None,
    moved_from: datetime | None = None,
    by_customer: bool = False,
    checkout_url: str | None = None,
) -> None:
    """The messages a change to a booking sends: `before` is its status before (None for a new
    one), `moved_from` its start before a move. `token` adds the customer's link when known."""
    business = await db.get_one(Business, booking.business_id)
    customer = await db.get_one(Customer, booking.customer_id)
    service = await db.get_one(Service, booking.service_id)
    hello = f"Hola {called(customer)}"
    what = f"{service.name} en {business.name}, {when(business, booking.starts_at)}"
    link = f" Tu reserva: {manage_url(settings, token)}" if token else ""
    own = f" {business.booked_message}" if business.booked_message else ""
    if service.arrive_early_minutes:
        own += f" Te pedimos llegar {service.arrive_early_minutes} minutos antes."
    if service.meeting_url:
        own += f" Link de la videollamada: {service.meeting_url}"
    if service.prepare_text:
        own += f" Para tu turno: {service.prepare_text}"
    from app.api.growth import location_line

    own += await location_line(db, booking)
    now_status = booking.status
    body: tuple[NotificationKind, str] | None = None
    if now_status == BookingStatus.CANCELLED and before != now_status:
        booking.cancelled_at = at
        fee = cancel_fee(business, booking, at) if by_customer else 0
        if fee and business.forgive_first_late_cancel:
            # The first late cancel is let go; from the second on it's charged.
            before_fees = await db.scalar(
                select(func.count(CustomerCharge.id)).where(
                    CustomerCharge.customer_id == customer.id,
                    CustomerCharge.kind == ChargeKind.LATE_CANCEL,
                )
            )
            forgiven = await db.scalar(
                select(func.count(Booking.id)).where(
                    Booking.customer_id == customer.id,
                    Booking.id != booking.id,
                    Booking.staff_note.startswith("[perdonada]"),
                )
            )
            if not before_fees and not forgiven:
                fee = 0
                booking.staff_note = ("[perdonada] cancelación tarde. " + booking.staff_note)[:1000]
        if fee:
            await add_charge(db, business, booking, customer, ChargeKind.LATE_CANCEL, fee, at)
    if now_status == BookingStatus.NO_SHOW and before != now_status:
        await add_charge(
            db, business, booking, customer, ChargeKind.NO_SHOW, business.no_show_fee_minor, at
        )
    if before == BookingStatus.NO_SHOW and now_status != BookingStatus.NO_SHOW:
        await waive_booking_charge(db, booking, at)
    if now_status == BookingStatus.COMPLETED and before != now_status:
        await use_supplies(db, business, booking)
    if (
        now_status == BookingStatus.COMPLETED
        and before != now_status
        and business.auto_tag
        and business.auto_tag_visits > 0
        and business.auto_tag not in customer.tags
        and await completed_visits(db, customer) >= business.auto_tag_visits
    ):
        # A regular gets the business's tag by themselves.
        customer.tags = [*customer.tags, business.auto_tag]
    if before is None and business.welcome_message:
        earlier = await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.customer_id == customer.id, Booking.id != booking.id
            )
        )
        if not earlier:
            own += f" {business.welcome_message}"

    if before is None:
        if now_status == BookingStatus.CONFIRMED:
            body = (
                NotificationKind.BOOKED,
                f"{hello}, tu turno de {what} está confirmado.{own}{link}",
            )
        elif now_status == BookingStatus.PENDING_APPROVAL:
            body = (
                NotificationKind.REQUESTED,
                f"{hello}, recibimos tu pedido de turno de {what}. Te avisamos cuando el negocio "
                f"lo acepte.{link}",
            )
    elif moved_from is not None and now_status in ACTIVE_STATUSES:
        body = (NotificationKind.MOVED, f"{hello}, tu turno pasó a {what}.{link}")
    elif before != now_status:
        if now_status == BookingStatus.CONFIRMED:
            body = (
                NotificationKind.CONFIRMED,
                f"{hello}, tu turno de {what} está confirmado.{own}",
            )
        elif (
            now_status == BookingStatus.PENDING_DEPOSIT and before == BookingStatus.PENDING_APPROVAL
        ):
            pay = f" Pagá la seña acá: {checkout_url}" if checkout_url else ""
            body = (
                NotificationKind.DEPOSIT_REQUESTED,
                f"{hello}, el negocio aceptó tu turno de {what}. Para confirmarlo falta la seña."
                f"{pay}",
            )
        elif now_status == BookingStatus.CANCELLED and before == BookingStatus.PENDING_APPROVAL:
            body = (
                NotificationKind.REJECTED,
                f"{hello}, el negocio no pudo tomar tu turno de {what}. Podés elegir otro horario "
                f"en {page_url(settings, business)}",
            )
        elif now_status == BookingStatus.COMPLETED:
            # The business's own words, when it has them, in place of the default thanks.
            thanks = business.thanks_message or f"gracias por venir a {business.name}."
            body = (
                NotificationKind.REVIEW_REQUEST,
                f"{hello}, {thanks} ¿Cómo te fue? Podés dejar tu reseña con el link de tu reserva.",
            )
        elif now_status == BookingStatus.CANCELLED:
            text = (
                f"{hello}, cancelaste tu turno de {what}."
                if by_customer
                else f"{hello}, el negocio canceló tu turno de {what}."
            )
            if business.cancelled_message:
                text += f" {business.cancelled_message}"
            body = (NotificationKind.CANCELLED, text)
    if body is not None:
        send_at = at
        if body[0] == NotificationKind.REVIEW_REQUEST and business.review_delay_hours > 0:
            send_at = at + timedelta(hours=business.review_delay_hours)
        await queue(db, business, customer, body[0], body[1], send_at, booking)
    if now_status == BookingStatus.COMPLETED and before != now_status and business.loyalty_visits:
        stamps, _ = card(business, await completed_visits(db, customer), customer.rewards_used)
        if stamps == business.loyalty_visits:
            reward = f" Tu premio: {business.loyalty_reward}." if business.loyalty_reward else ""
            await queue(
                db,
                business,
                customer,
                NotificationKind.LOYALTY,
                f"{hello}, ¡completaste tu tarjeta de {business.name}!{reward} Te lo damos en tu "
                "próxima visita.",
                at,
                booking,
            )

    if now_status == BookingStatus.COMPLETED and before != now_status:
        await schedule_rebook(db, settings, business, customer, service, booking, at)
        if service.followup_days > 0 and service.followup_message:
            await queue(
                db,
                business,
                customer,
                NotificationKind.FOLLOWUP,
                f"{hello}. {service.followup_message}",
                max(at, booking.ends_at) + timedelta(days=service.followup_days),
                booking,
            )
    elif before == BookingStatus.COMPLETED and now_status != before:
        await cancel_rebook(db, booking=booking, at=at)
        await db.execute(
            update(Notification)
            .where(
                Notification.booking_id == booking.id,
                Notification.kind == NotificationKind.FOLLOWUP,
                Notification.send_at > at,
                Notification.cancelled.is_(False),
            )
            .values(cancelled=True)
        )
    if before is None and now_status in ACTIVE_STATUSES:
        # They booked again: no need to invite them back.
        await cancel_rebook(db, customer=customer, at=at)

    if now_status == BookingStatus.PENDING_DEPOSIT and before != now_status:
        await schedule_deposit_reminder(db, business, customer, service, booking, at, link)
    elif before == BookingStatus.PENDING_DEPOSIT and now_status != before:
        await cancel_deposit_reminders(db, booking, at)

    if now_status in ACTIVE_STATUSES:
        # One reminder per booking time: a new booking, a move, or one active again after a late
        # payment gets it; going from pending to confirmed keeps the one it has.
        if before is None or moved_from is not None or before not in ACTIVE_STATUSES:
            await schedule_reminder(db, business, booking, at)
    else:
        await cancel_reminders(db, booking, at)
    if before in ACTIVE_STATUSES and now_status in (BookingStatus.CANCELLED, BookingStatus.EXPIRED):
        # It won't happen: the package session, gift card amount and coupon use go back.
        await release_credits(db, booking)
    if before in ACTIVE_STATUSES and now_status not in ACTIVE_STATUSES:
        await offer_freed_time(
            db, settings, business, booking.service_id, booking.starts_at, at, booking.resource_id
        )
    elif moved_from is not None:
        # The old time is free now; tell whoever waits for that day.
        await offer_freed_time(
            db, settings, business, booking.service_id, moved_from, at, booking.resource_id
        )
    from app.api.growth import emit, on_completed, on_uncompleted

    if now_status == BookingStatus.COMPLETED and before != now_status:
        await on_completed(db, business, booking)
    elif before == BookingStatus.COMPLETED and now_status != before:
        await on_uncompleted(db, booking)
    event = {
        BookingStatus.CANCELLED: "booking.cancelled",
        BookingStatus.COMPLETED: "booking.completed",
        BookingStatus.NO_SHOW: "booking.no_show",
    }.get(now_status)
    if before is None:
        await emit(db, booking, "booking.created")
    elif moved_from is not None:
        await emit(db, booking, "booking.moved")
    elif event and before != now_status:
        await emit(db, booking, event)
    if before == BookingStatus.PENDING_DEPOSIT and now_status == BookingStatus.CONFIRMED:
        await emit(db, booking, "deposit.paid")
    from app.api.flows import forms_for_booking, run_automations

    if before is None:
        await run_automations(db, settings, business, booking, ["booking.created"], at)
        if now_status != BookingStatus.CANCELLED:
            await forms_for_booking(db, settings, business, booking, at)
    elif event and before != now_status and moved_from is None:
        await run_automations(db, settings, business, booking, [event], at)


async def resend_booking(db: AsyncSession, booking: Booking, at: datetime) -> Notification:
    """The booking's details sent again now, with its code; the private link isn't kept, so it
    doesn't go."""
    business = await db.get_one(Business, booking.business_id)
    customer = await db.get_one(Customer, booking.customer_id)
    service = await db.get_one(Service, booking.service_id)
    what = f"{service.name} en {business.name}, {when(business, booking.starts_at)}"
    extra = f" Link de la videollamada: {service.meeting_url}" if service.meeting_url else ""
    body = (
        f"Hola {called(customer)}, te reenviamos los datos de tu turno: {what}. "
        f"Código {booking.code}.{extra}"
    )
    return await queue(
        db, business, customer, NotificationKind.CONFIRMED, body, at, booking=booking
    )


def notification_status(notification: Notification, booking: Booking | None, at: datetime) -> str:
    """scheduled, sent (simulated), muted (the customer asked for no messages), cancelled, or
    skipped: a reminder for a booking that stopped being active."""
    if notification.muted:
        return "muted"
    if notification.cancelled:
        return "cancelled"
    if notification.send_at > at:
        return "scheduled"
    if (
        notification.kind == NotificationKind.REMINDER
        and booking is not None
        and booking.status not in ACTIVE_STATUSES
    ):
        return "skipped"
    if (
        notification.kind == NotificationKind.DEPOSIT_REMINDER
        and booking is not None
        and booking.status != BookingStatus.PENDING_DEPOSIT
    ):
        return "skipped"
    return "sent"


def next_birthday(month: int, day: int, today: date) -> date:
    """The next time that birthday comes, today included; February 29 is the 28th in other
    years."""
    for year in (today.year, today.year + 1):
        try:
            candidate = date(year, month, day)
        except ValueError:
            candidate = date(year, 2, 28)
        if candidate >= today:
            return candidate
    raise AssertionError("unreachable")


DEFAULT_BIRTHDAY = "¡Feliz cumpleaños, {nombre}! Te saludamos desde {negocio}."


async def schedule_birthday(
    db: AsyncSession, business: Business, customer: Customer, at: datetime
) -> None:
    """The greeting for the customer's next birthday at 10:00 local time, replacing one not
    yet sent. Only with the greeting on, a birthday set and promotions accepted."""
    await db.execute(
        update(Notification)
        .where(
            Notification.customer_id == customer.id,
            Notification.kind == NotificationKind.BIRTHDAY,
            Notification.send_at > at,
            Notification.cancelled.is_(False),
        )
        .values(cancelled=True)
    )
    if (
        not business.birthday_greeting
        or not customer.accepts_marketing
        or customer.birth_month is None
        or customer.birth_day is None
    ):
        return
    tz = ZoneInfo(business.timezone)
    today = at.astimezone(tz).date()
    day = next_birthday(customer.birth_month, customer.birth_day, today)
    send_at = datetime.combine(day, time(10), tzinfo=tz)
    if send_at <= at:
        day = next_birthday(customer.birth_month, customer.birth_day, today + timedelta(days=1))
        send_at = datetime.combine(day, time(10), tzinfo=tz)
    template = business.birthday_message or DEFAULT_BIRTHDAY
    body = template.replace("{nombre}", customer.full_name).replace("{negocio}", business.name)
    await queue(db, business, customer, NotificationKind.BIRTHDAY, body, send_at)


async def refresh_birthdays(db: AsyncSession, business: Business, at: datetime) -> None:
    """Make sure every customer who should get a greeting has the next one queued; one that
    already went out leaves the next year's to be queued here."""
    if not business.birthday_greeting:
        return
    pending = select(Notification.customer_id).where(
        Notification.business_id == business.id,
        Notification.kind == NotificationKind.BIRTHDAY,
        Notification.send_at > at,
        Notification.cancelled.is_(False),
    )
    customers = await db.scalars(
        select(Customer).where(
            Customer.business_id == business.id,
            Customer.accepts_marketing.is_(True),
            Customer.birth_month.is_not(None),
            Customer.id.not_in(pending),
        )
    )
    for customer in customers:
        await schedule_birthday(db, business, customer, at)


async def staff_message(
    db: AsyncSession, business: Business, kind: str, to: str, body: str
) -> StaffMessage | None:
    """A message to someone of the team or the business itself (simulated, like the rest);
    none without a number to send it to."""
    if not to:
        return None
    message = StaffMessage(business_id=business.id, kind=kind, to=to, body=body[:2000])
    db.add(message)
    await db.flush()
    return message


async def tell_team_new_booking(
    db: AsyncSession, business: Business, booking: Booking, at: datetime
) -> None:
    """For a booking made online: its professional hears of it when they asked to, and the
    business when it's for today and it asked to."""
    service = await db.get_one(Service, booking.service_id)
    customer = await db.get_one(Customer, booking.customer_id)
    resource = await db.get_one(Resource, booking.resource_id)
    starts = when(business, booking.starts_at)
    text = f"Turno nuevo: {service.name} con {customer.full_name}, {starts}."
    if resource.notify_new:
        await staff_message(db, business, "new_booking", resource.phone, text)
    tz = ZoneInfo(business.timezone)
    if (
        business.same_day_alert
        and booking.starts_at.astimezone(tz).date() == at.astimezone(tz).date()
    ):
        await staff_message(
            db,
            business,
            "same_day",
            business.whatsapp or business.phone,
            f"Reservaron para hoy. {text} ({resource.name})",
        )


async def tell_team_arrived(db: AsyncSession, business: Business, booking: Booking) -> None:
    """The professional hears their customer arrived, when they asked for notices."""
    resource = await db.get_one(Resource, booking.resource_id)
    if not resource.notify_new:
        return
    customer = await db.get_one(Customer, booking.customer_id)
    await staff_message(
        db,
        business,
        "arrived",
        resource.phone,
        f"Llegó {customer.full_name} para su turno de las {when(business, booking.starts_at)}.",
    )
