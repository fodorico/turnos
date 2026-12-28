import math

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.auth import CurrentUser, DbSession, OwnerUser
from app.models import Business, Resource, ResourcePrice, Service, ServiceExtra
from app.schemas import (
    BulkPrice,
    BulkPriced,
    ComboIn,
    ErrorRead,
    Question,
    ResourcePriceItem,
    ResourcePricesUpdate,
    ServiceCreate,
    ServiceOrder,
    ServiceRead,
    ServiceUpdate,
)

router = APIRouter(prefix="/api/services", tags=["services"])

ERRORS: dict[int | str, dict[str, object]] = {
    404: {"model": ErrorRead},
    422: {"model": ErrorRead, "description": "unknown_resource: a resource of another business"},
}


def _read(service: Service) -> ServiceRead:
    return ServiceRead(
        id=service.id,
        name=service.name,
        description=service.description,
        duration_minutes=service.duration_minutes,
        buffer_minutes=service.buffer_minutes,
        rebook_days=service.rebook_days,
        new_customers_only=service.new_customers_only,
        color=service.color,
        was_price_minor=service.was_price_minor,
        returning_only=service.returning_only,
        meeting_url=service.meeting_url,
        photo_url=service.photo_url,
        video_url=service.video_url,
        buffer_before_minutes=service.buffer_before_minutes,
        first_slot_only=service.first_slot_only,
        fixed_times=service.fixed_times,
        weekly_repeat_max=service.weekly_repeat_max,
        price_hidden=service.price_hidden,
        consent_text=service.consent_text,
        price_options=service.price_options,
        ask_photo=service.ask_photo,
        variants=service.variants,
        request_only=service.request_only,
        group_discount_percent=service.group_discount_percent,
        members_only=service.members_only,
        team_note_template=service.team_note_template,
        prepare_text=service.prepare_text,
        unlisted=service.unlisted,
        deposit_non_refundable=service.deposit_non_refundable,
        includes=service.includes,
        keywords=service.keywords,
        max_seats=service.max_seats,
        min_days_between=service.min_days_between,
        featured=service.featured,
        online_capacity=service.online_capacity,
        min_seats=service.min_seats,
        only_tag=service.only_tag,
        requires_service_id=service.requires_service_id,
        suggest_service_id=service.suggest_service_id,
        badge=service.badge,
        reminder_hours=service.reminder_hours,
        once_per_customer=service.once_per_customer,
        hide_duration=service.hide_duration,
        max_upcoming=service.max_upcoming,
        slot_step_minutes=service.slot_step_minutes,
        commission_percent=service.commission_percent,
        price_note=service.price_note,
        arrive_early_minutes=service.arrive_early_minutes,
        followup_days=service.followup_days,
        followup_message=service.followup_message,
        starts_from=service.starts_from,
        starts_until=service.starts_until,
        at_home=service.at_home,
        requires_approval=service.requires_approval,
        deposit_first_visit_only=service.deposit_first_visit_only,
        note_hint=service.note_hint,
        note_required=service.note_required,
        asks_attendee=service.asks_attendee,
        max_per_week=service.max_per_week,
        available_from=service.available_from,
        available_until=service.available_until,
        category=service.category,
        online=service.online,
        daily_limit=service.daily_limit,
        weekdays=list(service.weekdays),
        customer_note=service.customer_note,
        min_notice_minutes=service.min_notice_minutes,
        max_days_ahead=service.max_days_ahead,
        price_from=service.price_from,
        cancel_until_hours=service.cancel_until_hours,
        price_minor=service.price_minor,
        deposit_kind=service.deposit_kind,
        deposit_value=service.deposit_value,
        deposit_minor=service.deposit_minor(),
        is_active=service.is_active,
        resource_ids=sorted(resource.id for resource in service.resources),
        questions=[Question.model_validate(item) for item in service.questions],
        capacity=service.capacity,
        sort_order=service.sort_order,
    )


async def _resources(db: DbSession, business_id: int, ids: list[int]) -> list[Resource]:
    resources = list(
        await db.scalars(
            select(Resource).where(Resource.id.in_(ids), Resource.business_id == business_id)
        )
    )
    if len(resources) != len(set(ids)):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "unknown_resource")
    return resources


async def _owned(db: DbSession, business_id: int, service_id: int) -> Service:
    service = await db.scalar(
        select(Service)
        .where(Service.id == service_id, Service.business_id == business_id)
        .options(selectinload(Service.resources))
    )
    if service is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
    return service


@router.get("")
async def list_services(user: CurrentUser, db: DbSession) -> list[ServiceRead]:
    from app.api.flows import apply_due_prices
    from app.bookings import now

    business = await db.get_one(Business, user.business_id)
    if await apply_due_prices(db, business, now()):
        await db.commit()
    services = await db.scalars(
        select(Service)
        .where(Service.business_id == user.business_id)
        .options(selectinload(Service.resources))
        .order_by(Service.sort_order, Service.id)
    )
    return [_read(service) for service in services]


@router.post("/prices", responses={403: {"model": ErrorRead}})
async def change_prices(body: BulkPrice, user: OwnerUser, db: DbSession) -> BulkPriced:
    """Raise (or lower) every price at once by a percent, for all services or one category, and
    what each professional charges for them, rounded to whole units. Bookings already made keep
    their price."""
    done = await apply_price_change(db, user.business_id, body)
    await db.commit()
    return done


async def apply_price_change(db: AsyncSession, business_id: int, body: BulkPrice) -> BulkPriced:
    """The change itself, without committing; a scheduled raise uses it too."""
    # Prices are kept in hundredths, as everywhere in Turnos.
    step = body.round_to * 100

    def changed(price: int) -> int:
        # Half a step goes up, as people round prices.
        raised = price * (100 + body.percent) / 100
        return max(0, math.floor(raised / step + 0.5) * step) if price > 0 else 0

    services = list(
        await db.scalars(
            select(Service).where(
                Service.business_id == business_id,
                *([Service.category == body.category] if body.category else []),
            )
        )
    )
    for service in services:
        service.price_minor = changed(service.price_minor)
    own = []
    if body.include_professionals and services:
        own = list(
            await db.scalars(
                select(ResourcePrice).where(
                    ResourcePrice.service_id.in_([service.id for service in services])
                )
            )
        )
        for item in own:
            item.price_minor = changed(item.price_minor)
    return BulkPriced(services=len(services), professional_prices=len(own))


@router.put("/order", responses={403: {"model": ErrorRead}, 422: {"model": ErrorRead}})
async def order_services(body: ServiceOrder, user: OwnerUser, db: DbSession) -> list[ServiceRead]:
    """Put the services in the order given, for the booking page and the panel. Every service of
    the business, once each (422 invalid_order otherwise)."""
    services = {
        service.id: service
        for service in await db.scalars(
            select(Service)
            .where(Service.business_id == user.business_id)
            .options(selectinload(Service.resources))
        )
    }
    if len(body.ids) != len(set(body.ids)) or set(body.ids) != set(services):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_order")
    for position, service_id in enumerate(body.ids):
        services[service_id].sort_order = position
    await db.commit()
    return [_read(services[service_id]) for service_id in body.ids]


@router.post("", status_code=status.HTTP_201_CREATED, responses=ERRORS)
async def create_service(body: ServiceCreate, user: OwnerUser, db: DbSession) -> ServiceRead:
    """What customers book, how long it takes, its price and the deposit it asks for."""
    resources = await _resources(db, user.business_id, body.resource_ids)
    for linked in (body.requires_service_id, body.suggest_service_id):
        if linked:
            await _owned(db, user.business_id, linked)
    service = Service(
        business_id=user.business_id,
        resources=resources,
        **body.model_dump(exclude={"resource_ids", "questions"}),
        questions=[question.model_dump() for question in body.questions],
    )
    db.add(service)
    await db.commit()
    return _read(await _owned(db, user.business_id, service.id))


# The fields a copy takes from its original; the name gets " (copia)".
COPIED = (
    "description",
    "duration_minutes",
    "buffer_minutes",
    "rebook_days",
    "new_customers_only",
    "color",
    "was_price_minor",
    "returning_only",
    "meeting_url",
    "photo_url",
    "video_url",
    "buffer_before_minutes",
    "first_slot_only",
    "fixed_times",
    "weekly_repeat_max",
    "price_hidden",
    "consent_text",
    "price_options",
    "ask_photo",
    "variants",
    "request_only",
    "group_discount_percent",
    "members_only",
    "team_note_template",
    "prepare_text",
    "unlisted",
    "deposit_non_refundable",
    "includes",
    "keywords",
    "max_seats",
    "min_days_between",
    "featured",
    "online_capacity",
    "min_seats",
    "only_tag",
    "requires_service_id",
    "suggest_service_id",
    "badge",
    "reminder_hours",
    "once_per_customer",
    "hide_duration",
    "max_upcoming",
    "slot_step_minutes",
    "commission_percent",
    "price_note",
    "arrive_early_minutes",
    "followup_days",
    "followup_message",
    "starts_from",
    "starts_until",
    "at_home",
    "requires_approval",
    "deposit_first_visit_only",
    "note_hint",
    "note_required",
    "asks_attendee",
    "max_per_week",
    "available_from",
    "available_until",
    "category",
    "online",
    "daily_limit",
    "weekdays",
    "customer_note",
    "min_notice_minutes",
    "max_days_ahead",
    "price_from",
    "cancel_until_hours",
    "price_minor",
    "deposit_kind",
    "deposit_value",
    "capacity",
    "questions",
)


@router.post("/{service_id}/duplicate", status_code=status.HTTP_201_CREATED, responses=ERRORS)
async def duplicate_service(service_id: int, user: OwnerUser, db: DbSession) -> ServiceRead:
    """A copy of the service with its resources, questions and extras, to change from there.
    It starts turned off, so it isn't booked before it's ready."""
    original = await _owned(db, user.business_id, service_id)
    copy = Service(
        business_id=user.business_id,
        name=f"{original.name} (copia)"[:80],
        resources=list(original.resources),
        is_active=False,
        **{field: getattr(original, field) for field in COPIED},
    )
    db.add(copy)
    await db.flush()
    for extra in await db.scalars(
        select(ServiceExtra).where(ServiceExtra.service_id == original.id)
    ):
        db.add(
            ServiceExtra(
                business_id=user.business_id,
                service_id=copy.id,
                name=extra.name,
                price_minor=extra.price_minor,
                minutes=extra.minutes,
                is_active=extra.is_active,
            )
        )
    for own in await db.scalars(
        select(ResourcePrice).where(ResourcePrice.service_id == original.id)
    ):
        db.add(
            ResourcePrice(
                service_id=copy.id, resource_id=own.resource_id, price_minor=own.price_minor
            )
        )
    await db.commit()
    return _read(await _owned(db, user.business_id, copy.id))


@router.post("/combo", status_code=status.HTTP_201_CREATED, responses=ERRORS)
async def make_combo(body: ComboIn, user: OwnerUser, db: DbSession) -> ServiceRead:
    """A new service made of several, one after the other: their minutes and prices added up,
    less the discount, with whoever gives all of them. 422 same_service when one repeats; 422
    no_common_resource when nobody gives all of them."""
    if len(set(body.service_ids)) != len(body.service_ids):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "same_service")
    parts = [await _owned(db, user.business_id, sid) for sid in body.service_ids]
    common = set.intersection(*({r.id for r in part.resources} for part in parts))
    if not common:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "no_common_resource")
    total = sum(part.price_minor for part in parts)
    price = math.floor(total * (100 - body.discount_percent) / 100 / 100 + 0.5) * 100
    minutes = sum(part.duration_minutes for part in parts) + sum(
        part.buffer_minutes for part in parts[:-1]
    )
    first = parts[0]
    service = Service(
        business_id=user.business_id,
        name=body.name or " + ".join(part.name for part in parts)[:80],
        description=f"Incluye: {' + '.join(part.name for part in parts)}."[:1000],
        duration_minutes=min(minutes, 1440),
        price_minor=price,
        was_price_minor=total if price < total else 0,
        deposit_kind=first.deposit_kind,
        deposit_value=first.deposit_value,
        buffer_minutes=parts[-1].buffer_minutes,
        category=first.category,
        resources=[r for r in first.resources if r.id in common],
        is_active=True,
    )
    db.add(service)
    await db.commit()
    return _read(await _owned(db, user.business_id, service.id))


@router.get("/{service_id}/resource-prices", responses=ERRORS)
async def list_resource_prices(
    service_id: int, user: CurrentUser, db: DbSession
) -> list[ResourcePriceItem]:
    """The professionals with their own price for the service; the rest charge its price."""
    service = await _owned(db, user.business_id, service_id)
    rows = await db.scalars(
        select(ResourcePrice)
        .where(ResourcePrice.service_id == service.id)
        .order_by(ResourcePrice.resource_id)
    )
    return [ResourcePriceItem(resource_id=r.resource_id, price_minor=r.price_minor) for r in rows]


@router.put("/{service_id}/resource-prices", responses=ERRORS)
async def replace_resource_prices(
    service_id: int, body: ResourcePricesUpdate, user: OwnerUser, db: DbSession
) -> list[ResourcePriceItem]:
    """Replaces the professionals' own prices. Each must do the service (422 unknown_resource).
    Bookings already made keep their price."""
    service = await _owned(db, user.business_id, service_id)
    offered = {resource.id for resource in service.resources}
    ids = [item.resource_id for item in body.prices]
    if len(set(ids)) != len(ids) or not set(ids) <= offered:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "unknown_resource")
    for old in await db.scalars(
        select(ResourcePrice).where(ResourcePrice.service_id == service.id)
    ):
        await db.delete(old)
    await db.flush()
    for item in body.prices:
        db.add(
            ResourcePrice(
                service_id=service.id, resource_id=item.resource_id, price_minor=item.price_minor
            )
        )
    await db.commit()
    return sorted(body.prices, key=lambda item: item.resource_id)


@router.patch("/{service_id}", responses=ERRORS)
async def update_service(
    service_id: int, body: ServiceUpdate, user: OwnerUser, db: DbSession
) -> ServiceRead:
    """Changes apply to new bookings; those already made keep their price and deposit."""
    service = await _owned(db, user.business_id, service_id)
    changes = body.model_dump(exclude_unset=True, exclude_none=True)
    if "min_notice_minutes" in body.model_fields_set:
        service.min_notice_minutes = body.min_notice_minutes
        changes.pop("min_notice_minutes", None)
    if "max_days_ahead" in body.model_fields_set:
        service.max_days_ahead = body.max_days_ahead
        changes.pop("max_days_ahead", None)
    if "cancel_until_hours" in body.model_fields_set:
        service.cancel_until_hours = body.cancel_until_hours
        changes.pop("cancel_until_hours", None)
    for field in ("available_from", "available_until"):
        # Null opens that end again.
        if field in body.model_fields_set:
            setattr(service, field, getattr(body, field))
            changes.pop(field, None)
    if "suggest_service_id" in changes:
        offered = changes.pop("suggest_service_id")
        if offered and offered != service.id:
            await _owned(db, user.business_id, offered)
        service.suggest_service_id = offered if offered and offered != service.id else None
    if "requires_service_id" in changes:
        needed = changes.pop("requires_service_id")
        if needed and needed != service.id:
            await _owned(db, user.business_id, needed)
        service.requires_service_id = needed if needed and needed != service.id else None
    if "resource_ids" in changes:
        service.resources = await _resources(db, user.business_id, changes.pop("resource_ids"))
    if "questions" in changes:
        changes.pop("questions")
        service.questions = [question.model_dump() for question in body.questions or []]
    for field, value in changes.items():
        setattr(service, field, value)
    if service.deposit_kind == service.deposit_kind.PERCENT and service.deposit_value > 100:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "deposit_percent_range")
    await db.commit()
    return _read(await _owned(db, user.business_id, service.id))
