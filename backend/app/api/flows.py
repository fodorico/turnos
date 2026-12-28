"""Tanda 123: automations (when something happens to a booking, a message, a tag or points some
hours later, all simulated) and consultation forms the customer fills from a link."""

import base64
import binascii
import secrets
from datetime import datetime, timedelta
from typing import Any

from fastapi import APIRouter, HTTPException, Query, Request, Response, status
from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.auth import AppSettings, CurrentUser, DbSession, OwnerUser
from app.bookings import now, pair_answers
from app.config import Settings
from app.models import (
    Automation,
    Booking,
    BookingPhoto,
    BookingStatus,
    Business,
    Customer,
    FormRequest,
    IntakeForm,
    NotificationKind,
    PhotoKind,
    PriceSchedule,
    Service,
)
from app.notify import called, page_url, queue
from app.schemas import (
    AutomationIn,
    AutomationRead,
    BulkPrice,
    DelayIn,
    DelayRead,
    FinderAnswer,
    FinderStep,
    FormRequestRead,
    FormSend,
    IntakeFormIn,
    IntakeFormRead,
    PhotoRead,
    PriceScheduleIn,
    PriceScheduleRead,
    PublicFormFill,
    PublicFormRead,
    TeamPhotoUpload,
)

router = APIRouter(tags=["flows"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"description": "Not found"}}

MAX_AUTOMATIONS = 20
MAX_FORMS = 20


def _unprocessable(code: str) -> HTTPException:
    return HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, code)


def fill_in(text: str, customer: Customer, service: Service, business: Business, link: str) -> str:
    """The message with its blanks filled: {nombre}, {servicio}, {negocio} and {reservar}."""
    return (
        text.replace("{nombre}", called(customer))
        .replace("{servicio}", service.name)
        .replace("{negocio}", business.name)
        .replace("{reservar}", link)
    )[:1000]


# Automations


async def _service_of(db: AsyncSession, business_id: int, service_id: int | None) -> None:
    if service_id is None:
        return
    found = await db.scalar(
        select(Service.id).where(Service.id == service_id, Service.business_id == business_id)
    )
    if found is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")


def _check_automation(body: AutomationIn) -> None:
    if not body.message and not body.add_tag and not body.give_points:
        raise _unprocessable("does_nothing")


async def _automation(db: AsyncSession, business_id: int, automation_id: int) -> Automation:
    found = await db.scalar(
        select(Automation).where(
            Automation.id == automation_id, Automation.business_id == business_id
        )
    )
    if found is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "automation_not_found")
    return found


@router.get("/api/automations")
async def list_automations(user: CurrentUser, db: DbSession) -> list[AutomationRead]:
    rows = await db.scalars(
        select(Automation).where(Automation.business_id == user.business_id).order_by(Automation.id)
    )
    return [AutomationRead.model_validate(a) for a in rows]


@router.post("/api/automations", status_code=status.HTTP_201_CREATED)
async def create_automation(body: AutomationIn, user: CurrentUser, db: DbSession) -> AutomationRead:
    _check_automation(body)
    await _service_of(db, user.business_id, body.service_id)
    count = await db.scalar(
        select(func.count())
        .select_from(Automation)
        .where(Automation.business_id == user.business_id)
    )
    if (count or 0) >= MAX_AUTOMATIONS:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_automations")
    automation = Automation(business_id=user.business_id, **body.model_dump())
    db.add(automation)
    await db.commit()
    await db.refresh(automation)
    return AutomationRead.model_validate(automation)


@router.put("/api/automations/{automation_id}", responses=NOT_FOUND)
async def update_automation(
    automation_id: int, body: AutomationIn, user: CurrentUser, db: DbSession
) -> AutomationRead:
    _check_automation(body)
    automation = await _automation(db, user.business_id, automation_id)
    await _service_of(db, user.business_id, body.service_id)
    for key, value in body.model_dump().items():
        setattr(automation, key, value)
    await db.commit()
    await db.refresh(automation)
    return AutomationRead.model_validate(automation)


@router.delete(
    "/api/automations/{automation_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    responses=NOT_FOUND,
)
async def delete_automation(automation_id: int, user: CurrentUser, db: DbSession) -> Response:
    await db.delete(await _automation(db, user.business_id, automation_id))
    await db.commit()
    return Response(status_code=status.HTTP_204_NO_CONTENT)


async def _first_visit(db: AsyncSession, booking: Booking) -> bool:
    earlier = await db.scalar(
        select(func.count())
        .select_from(Booking)
        .where(
            Booking.customer_id == booking.customer_id,
            Booking.status == BookingStatus.COMPLETED,
            Booking.id != booking.id,
        )
    )
    return not earlier


async def run_automations(
    db: AsyncSession,
    settings: Settings,
    business: Business,
    booking: Booking,
    events: list[str],
    at: datetime,
) -> int:
    """Do what each active automation of these events asks for this booking; returns how many
    ran. Messages wait in the outbox for their hour, like every other message (simulated)."""
    if not events:
        return 0
    if "booking.completed" in events and await _first_visit(db, booking):
        events = [*events, "first_visit"]
    rules = list(
        await db.scalars(
            select(Automation).where(
                Automation.business_id == business.id,
                Automation.is_active.is_(True),
                Automation.trigger.in_(events),
            )
        )
    )
    rules = [r for r in rules if r.service_id is None or r.service_id == booking.service_id]
    if not rules:
        return 0
    customer = await db.get_one(Customer, booking.customer_id)
    service = await db.get_one(Service, booking.service_id)
    from app.api.growth import add_points

    for rule in rules:
        if rule.message:
            body = fill_in(rule.message, customer, service, business, page_url(settings, business))
            await queue(
                db,
                business,
                customer,
                NotificationKind.NOTICE,
                body,
                at + timedelta(hours=rule.delay_hours),
                booking,
            )
        tag = rule.add_tag.strip()
        if tag and tag not in (customer.tags or []):
            customer.tags = [*(customer.tags or []), tag][:20]
        if rule.give_points:
            add_points(
                db, customer, rule.give_points, "adjust", booking_id=booking.id, note=rule.name
            )
        rule.runs += 1
        rule.last_run_at = at
    return len(rules)


# Consultation forms


def _check_fields(body: IntakeFormIn) -> None:
    for field in body.fields:
        if field.kind == "choice" and len(field.options) < 2:
            raise _unprocessable("invalid_options")


async def _form(db: AsyncSession, business_id: int, form_id: int) -> IntakeForm:
    found = await db.scalar(
        select(IntakeForm).where(IntakeForm.id == form_id, IntakeForm.business_id == business_id)
    )
    if found is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "form_not_found")
    return found


async def _form_read(db: AsyncSession, form: IntakeForm) -> IntakeFormRead:
    sent = await db.scalar(
        select(func.count()).select_from(FormRequest).where(FormRequest.form_id == form.id)
    )
    filled = await db.scalar(
        select(func.count())
        .select_from(FormRequest)
        .where(FormRequest.form_id == form.id, FormRequest.done_at.is_not(None))
    )
    read = IntakeFormRead.model_validate(form)
    read.sent = sent or 0
    read.filled = filled or 0
    return read


async def _valid_services(db: AsyncSession, business_id: int, ids: list[int]) -> list[int]:
    if not ids:
        return []
    found = set(
        await db.scalars(
            select(Service.id).where(Service.business_id == business_id, Service.id.in_(ids))
        )
    )
    if found != set(ids):
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
    return sorted(found)


@router.get("/api/forms")
async def list_forms(user: CurrentUser, db: DbSession) -> list[IntakeFormRead]:
    rows = await db.scalars(
        select(IntakeForm).where(IntakeForm.business_id == user.business_id).order_by(IntakeForm.id)
    )
    return [await _form_read(db, f) for f in rows]


@router.post("/api/forms", status_code=status.HTTP_201_CREATED)
async def create_form(body: IntakeFormIn, user: CurrentUser, db: DbSession) -> IntakeFormRead:
    _check_fields(body)
    count = await db.scalar(
        select(func.count())
        .select_from(IntakeForm)
        .where(IntakeForm.business_id == user.business_id)
    )
    if (count or 0) >= MAX_FORMS:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_forms")
    data = body.model_dump()
    data["service_ids"] = await _valid_services(db, user.business_id, body.service_ids)
    form = IntakeForm(business_id=user.business_id, **data)
    db.add(form)
    await db.commit()
    await db.refresh(form)
    return await _form_read(db, form)


@router.put("/api/forms/{form_id}", responses=NOT_FOUND)
async def update_form(
    form_id: int, body: IntakeFormIn, user: CurrentUser, db: DbSession
) -> IntakeFormRead:
    _check_fields(body)
    form = await _form(db, user.business_id, form_id)
    data = body.model_dump()
    data["service_ids"] = await _valid_services(db, user.business_id, body.service_ids)
    for key, value in data.items():
        setattr(form, key, value)
    await db.commit()
    await db.refresh(form)
    return await _form_read(db, form)


@router.delete("/api/forms/{form_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND)
async def delete_form(form_id: int, user: CurrentUser, db: DbSession) -> Response:
    await db.delete(await _form(db, user.business_id, form_id))
    await db.commit()
    return Response(status_code=status.HTTP_204_NO_CONTENT)


def form_url(settings: Settings, token: str) -> str:
    return f"{settings.public_web_url.rstrip('/')}/formulario/{token}"


async def _request_read(
    db: AsyncSession, settings: Settings, request: FormRequest
) -> FormRequestRead:
    form = await db.get_one(IntakeForm, request.form_id)
    customer = await db.get_one(Customer, request.customer_id)
    return FormRequestRead(
        id=request.id,
        form_id=form.id,
        form_name=form.name,
        customer_id=customer.id,
        customer_name=customer.full_name,
        booking_id=request.booking_id,
        url=form_url(settings, request.token),
        answers=request.answers,
        signed_name=request.signed_name,
        done_at=request.done_at,
        created_at=request.created_at,
    )


async def send_form(
    db: AsyncSession,
    settings: Settings,
    business: Business,
    form: IntakeForm,
    customer: Customer,
    booking: Booking | None,
    at: datetime,
) -> FormRequest:
    """A link to fill the form, sent to the customer (simulated); a pending one is sent again."""
    pending = await db.scalar(
        select(FormRequest).where(
            FormRequest.form_id == form.id,
            FormRequest.customer_id == customer.id,
            FormRequest.done_at.is_(None),
        )
    )
    request = pending or FormRequest(
        business_id=business.id,
        form_id=form.id,
        customer_id=customer.id,
        booking_id=booking.id if booking else None,
        token=secrets.token_urlsafe(18),
    )
    if pending is None:
        db.add(request)
        await db.flush()
    body = (
        f"Hola {called(customer)}, antes de tu turno en {business.name} completá este "
        f"formulario ({form.name}): {form_url(settings, request.token)}"
    )
    await queue(db, business, customer, NotificationKind.NOTICE, body, at, booking)
    return request


async def forms_for_booking(
    db: AsyncSession, settings: Settings, business: Business, booking: Booking, at: datetime
) -> int:
    """Send the forms this booking's service needs and the customer hasn't filled lately."""
    forms = list(
        await db.scalars(
            select(IntakeForm).where(
                IntakeForm.business_id == business.id, IntakeForm.is_active.is_(True)
            )
        )
    )
    forms = [f for f in forms if not f.service_ids or booking.service_id in f.service_ids]
    if not forms:
        return 0
    customer = await db.get_one(Customer, booking.customer_id)
    sent = 0
    for form in forms:
        last = await db.scalar(
            select(func.max(FormRequest.done_at)).where(
                FormRequest.form_id == form.id, FormRequest.customer_id == customer.id
            )
        )
        if last is not None and (
            form.every_days == 0 or at - last < timedelta(days=form.every_days)
        ):
            continue
        await send_form(db, settings, business, form, customer, booking, at)
        sent += 1
    return sent


async def pending_forms(db: AsyncSession, booking: Booking) -> list[dict[str, str]]:
    """The forms the customer still has to fill, with their paths, for their booking page."""
    rows = await db.execute(
        select(IntakeForm.name, FormRequest.token)
        .join(IntakeForm, IntakeForm.id == FormRequest.form_id)
        .where(
            FormRequest.customer_id == booking.customer_id,
            FormRequest.done_at.is_(None),
            IntakeForm.is_active.is_(True),
        )
        .order_by(FormRequest.id)
    )
    return [{"name": name, "url": f"/formulario/{token}"} for name, token in rows.all()]


@router.post("/api/forms/{form_id}/send", status_code=status.HTTP_201_CREATED, responses=NOT_FOUND)
async def send_form_now(
    form_id: int, body: FormSend, user: CurrentUser, db: DbSession, settings: AppSettings
) -> FormRequestRead:
    business = await db.get_one(Business, user.business_id)
    form = await _form(db, business.id, form_id)
    customer = await db.scalar(
        select(Customer).where(Customer.id == body.customer_id, Customer.business_id == business.id)
    )
    if customer is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    booking = None
    if body.booking_id is not None:
        booking = await db.scalar(
            select(Booking).where(Booking.id == body.booking_id, Booking.business_id == business.id)
        )
        if booking is None:
            raise HTTPException(status.HTTP_404_NOT_FOUND, "booking_not_found")
    request = await send_form(db, settings, business, form, customer, booking, now())
    await db.commit()
    return await _request_read(db, settings, request)


@router.get("/api/form-requests")
async def list_form_requests(
    user: CurrentUser,
    db: DbSession,
    settings: AppSettings,
    customer_id: int | None = None,
    form_id: int | None = None,
    pending: bool | None = None,
    limit: int = Query(default=100, ge=1, le=200),
) -> list[FormRequestRead]:
    query = select(FormRequest).where(FormRequest.business_id == user.business_id)
    if customer_id is not None:
        query = query.where(FormRequest.customer_id == customer_id)
    if form_id is not None:
        query = query.where(FormRequest.form_id == form_id)
    if pending is True:
        query = query.where(FormRequest.done_at.is_(None))
    elif pending is False:
        query = query.where(FormRequest.done_at.is_not(None))
    rows = await db.scalars(query.order_by(FormRequest.id.desc()).limit(limit))
    return [await _request_read(db, settings, r) for r in rows]


async def _by_token(db: AsyncSession, token: str) -> tuple[FormRequest, IntakeForm]:
    request = await db.scalar(select(FormRequest).where(FormRequest.token == token))
    if request is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "form_not_found")
    return request, await db.get_one(IntakeForm, request.form_id)


async def _public_form(db: AsyncSession, request: FormRequest, form: IntakeForm) -> PublicFormRead:
    business = await db.get_one(Business, request.business_id)
    customer = await db.get_one(Customer, request.customer_id)
    return PublicFormRead(
        business_name=business.name,
        business_slug=business.slug,
        form_name=form.name,
        intro=form.intro,
        fields=form.fields,
        ask_name=form.ask_name,
        customer_name=called(customer),
        done=request.done_at is not None,
    )


@router.get("/api/public/forms/{token}", responses=NOT_FOUND)
async def read_public_form(token: str, db: DbSession) -> PublicFormRead:
    request, form = await _by_token(db, token)
    return await _public_form(db, request, form)


@router.post("/api/public/forms/{token}", responses=NOT_FOUND)
async def fill_public_form(
    token: str, body: PublicFormFill, request: Request, db: DbSession, settings: AppSettings
) -> PublicFormRead:
    from app.api.public import _guard

    _guard(request, settings, "")
    sent, form = await _by_token(db, token)
    if sent.done_at is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "form_done")
    if form.ask_name and not body.signed_name:
        raise _unprocessable("missing_name")
    sent.answers = pair_answers(form.fields, body.answers)
    sent.signed_name = body.signed_name
    sent.done_at = now()
    await db.commit()
    return await _public_form(db, sent, form)


# Tanda 124: the "help me choose" guide and the visit's before and after pictures


def finder_for(business: Business, shown: list[int]) -> list[FinderStep]:
    """The guide with only the services on the page; answers left with none are dropped, and a
    question left with fewer than two answers too."""
    on_page = set(shown)
    steps = []
    for step in business.finder or []:
        answers = []
        for answer in step.get("answers", []):
            ids = [i for i in answer.get("service_ids", []) if i in on_page]
            if ids:
                answers.append(FinderAnswer(label=answer["label"], service_ids=ids))
        if len(answers) >= 2:
            steps.append(FinderStep(question=step["question"], answers=answers))
    return steps


MAX_TEAM_PHOTOS = 6
TEAM_KINDS = (PhotoKind.BEFORE, PhotoKind.AFTER)


@router.post("/api/bookings/{booking_id}/photos", status_code=status.HTTP_201_CREATED)
async def add_team_photo(
    booking_id: int, body: TeamPhotoUpload, user: CurrentUser, db: DbSession
) -> PhotoRead:
    """A before or after picture of the visit, which the customer sees on their booking. 422
    invalid_photo when it isn't a picture or is over 2 MB; 409 too_many_photos after 6."""
    from app.api.storefront import MAX_PHOTO_BYTES, SIGNATURES

    booking = await db.scalar(
        select(Booking).where(Booking.id == booking_id, Booking.business_id == user.business_id)
    )
    if booking is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "booking_not_found")
    try:
        data = base64.b64decode(body.data, validate=True)
    except (binascii.Error, ValueError) as error:
        raise _unprocessable("invalid_photo") from error
    if (
        not data
        or len(data) > MAX_PHOTO_BYTES
        or not data.startswith(SIGNATURES[body.content_type])
    ):
        raise _unprocessable("invalid_photo")
    count = await db.scalar(
        select(func.count(BookingPhoto.id)).where(
            BookingPhoto.booking_id == booking.id, BookingPhoto.kind.in_(TEAM_KINDS)
        )
    )
    if (count or 0) >= MAX_TEAM_PHOTOS:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_photos")
    photo = BookingPhoto(
        business_id=booking.business_id,
        booking_id=booking.id,
        kind=PhotoKind(body.kind),
        content_type=body.content_type,
        data=data,
    )
    db.add(photo)
    await db.commit()
    await db.refresh(photo)
    return PhotoRead(
        id=photo.id,
        kind=photo.kind.value,
        content_type=photo.content_type,
        created_at=photo.created_at,
    )


@router.delete(
    "/api/photos/{photo_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND
)
async def delete_team_photo(photo_id: int, user: CurrentUser, db: DbSession) -> Response:
    """Take off a before or after picture; the customer's own pictures stay."""
    photo = await db.scalar(
        select(BookingPhoto).where(
            BookingPhoto.id == photo_id,
            BookingPhoto.business_id == user.business_id,
            BookingPhoto.kind.in_(TEAM_KINDS),
        )
    )
    if photo is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "photo_not_found")
    await db.delete(photo)
    await db.commit()
    return Response(status_code=status.HTTP_204_NO_CONTENT)


async def visit_photos(db: AsyncSession, booking: Booking) -> list[dict[str, Any]]:
    rows = await db.execute(
        select(BookingPhoto.id, BookingPhoto.kind)
        .where(BookingPhoto.booking_id == booking.id, BookingPhoto.kind.in_(TEAM_KINDS))
        .order_by(BookingPhoto.id)
    )
    return [{"id": pid, "kind": kind.value} for pid, kind in rows.all()]


@router.get("/api/public/bookings/{token}/photos/{photo_id}", responses=NOT_FOUND)
async def public_visit_photo(token: str, photo_id: int, db: DbSession) -> Response:
    """A before or after picture of the customer's own visit."""
    from app.api.public import _booking

    booking = await _booking(db, token)
    photo = await db.scalar(
        select(BookingPhoto).where(
            BookingPhoto.id == photo_id,
            BookingPhoto.booking_id == booking.id,
            BookingPhoto.kind.in_(TEAM_KINDS),
        )
    )
    if photo is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "photo_not_found")
    return Response(
        photo.data,
        media_type=photo.content_type,
        headers={"Cache-Control": "private, max-age=3600", "X-Content-Type-Options": "nosniff"},
    )


# Tanda 125: price raises scheduled for a day

MAX_SCHEDULES = 12


async def apply_due_prices(db: AsyncSession, business: Business, at: datetime) -> int:
    """Apply the raises whose day came; returns how many. The caller commits."""
    from app.api.services import apply_price_change
    from app.club import local_day

    today = local_day(business, at)
    due = list(
        await db.scalars(
            select(PriceSchedule)
            .where(
                PriceSchedule.business_id == business.id,
                PriceSchedule.applied_at.is_(None),
                PriceSchedule.apply_on <= today,
            )
            .order_by(PriceSchedule.apply_on, PriceSchedule.id)
            .with_for_update()
        )
    )
    for schedule in due:
        await apply_price_change(
            db,
            business.id,
            BulkPrice(
                percent=schedule.percent,
                category=schedule.category,
                round_to=schedule.round_to,
                include_professionals=schedule.include_professionals,
            ),
        )
        schedule.applied_at = at
    return len(due)


@router.get("/api/price-schedules")
async def list_price_schedules(user: CurrentUser, db: DbSession) -> list[PriceScheduleRead]:
    rows = await db.scalars(
        select(PriceSchedule)
        .where(PriceSchedule.business_id == user.business_id)
        .order_by(PriceSchedule.apply_on.desc(), PriceSchedule.id.desc())
        .limit(50)
    )
    return [PriceScheduleRead.model_validate(r) for r in rows]


@router.post("/api/price-schedules", status_code=status.HTTP_201_CREATED)
async def create_price_schedule(
    body: PriceScheduleIn, user: OwnerUser, db: DbSession
) -> PriceScheduleRead:
    """A raise for a day after today; 422 past_date otherwise."""
    from app.club import local_day

    business = await db.get_one(Business, user.business_id)
    if body.apply_on <= local_day(business, now()):
        raise _unprocessable("past_date")
    pending = await db.scalar(
        select(func.count())
        .select_from(PriceSchedule)
        .where(PriceSchedule.business_id == business.id, PriceSchedule.applied_at.is_(None))
    )
    if (pending or 0) >= MAX_SCHEDULES:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_schedules")
    schedule = PriceSchedule(business_id=business.id, **body.model_dump())
    db.add(schedule)
    await db.commit()
    await db.refresh(schedule)
    return PriceScheduleRead.model_validate(schedule)


@router.delete(
    "/api/price-schedules/{schedule_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    responses=NOT_FOUND,
)
async def delete_price_schedule(schedule_id: int, user: OwnerUser, db: DbSession) -> Response:
    schedule = await db.scalar(
        select(PriceSchedule).where(
            PriceSchedule.id == schedule_id, PriceSchedule.business_id == user.business_id
        )
    )
    if schedule is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "schedule_not_found")
    if schedule.applied_at is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "already_applied")
    await db.delete(schedule)
    await db.commit()
    return Response(status_code=status.HTTP_204_NO_CONTENT)


# Tanda 128: the delay the team is running with today


def delay_today(business: Business, at: datetime) -> int:
    from app.club import local_day

    return business.delay_minutes if business.delay_on == local_day(business, at) else 0


def delay_for(business: Business, booking: Booking, at: datetime) -> int:
    """Today's delay for a booking of today that hasn't ended and is still on."""
    from app.club import local_day

    minutes = delay_today(business, at)
    if (
        not minutes
        or local_day(business, booking.starts_at) != local_day(business, at)
        or booking.ends_at <= at
        or booking.status
        not in (
            BookingStatus.CONFIRMED,
            BookingStatus.PENDING_DEPOSIT,
            BookingStatus.PENDING_APPROVAL,
        )
    ):
        return 0
    return minutes


@router.get("/api/business/delay")
async def read_delay(user: CurrentUser, db: DbSession) -> DelayRead:
    business = await db.get_one(Business, user.business_id)
    return DelayRead(minutes=delay_today(business, now()))


@router.put("/api/business/delay")
async def set_delay(body: DelayIn, user: CurrentUser, db: DbSession) -> DelayRead:
    """Running late today: customers of today see it on their booking and the page; with
    `tell`, each one still to come gets a message (simulated). It goes away at midnight."""
    from app.club import local_day

    business = await db.get_one(Business, user.business_id)
    at = now()
    today = local_day(business, at)
    business.delay_minutes = body.minutes
    business.delay_on = today if body.minutes else None
    told = 0
    if body.tell and body.minutes:
        seen: set[int] = set()
        rows = await db.scalars(
            select(Booking).where(
                Booking.business_id == business.id,
                Booking.starts_at > at,
                Booking.status == BookingStatus.CONFIRMED,
            )
        )
        for booking in rows:
            if local_day(business, booking.starts_at) != today or booking.customer_id in seen:
                continue
            seen.add(booking.customer_id)
            customer = await db.get_one(Customer, booking.customer_id)
            text = (
                f"Hola {called(customer)}, en {business.name} hoy vamos con unos "
                f"{body.minutes} minutos de demora. Si te sirve, vení un poco más tarde."
            )
            await queue(db, business, customer, NotificationKind.NOTICE, text, at, booking)
        told = len(seen)
    await db.commit()
    return DelayRead(minutes=body.minutes, told=told)
