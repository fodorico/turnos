import json

from fastapi import APIRouter, HTTPException, Response, status
from sqlalchemy import delete, select, update
from sqlalchemy.orm import selectinload

from app.auth import CurrentUser, DbSession, OwnerUser
from app.bookings import now
from app.models import (
    Booking,
    Business,
    Closure,
    Customer,
    Expense,
    Notification,
    NotificationKind,
    Product,
    Resource,
    Service,
)
from app.notify import refresh_birthdays
from app.pause import refresh_pause
from app.schemas import (
    BookingRead,
    BusinessRead,
    BusinessUpdate,
    ClosureCreate,
    ClosureRead,
    ErrorRead,
    ExpenseRead,
    ProductRead,
)
from app.slugs import reserved

router = APIRouter(prefix="/api/business", tags=["business"])


@router.get("")
async def get_business(user: CurrentUser, db: DbSession) -> BusinessRead:
    business = await db.get_one(Business, user.business_id)
    if refresh_pause(business, now()):
        await db.commit()
    return BusinessRead.model_validate(business)


@router.patch("", responses={403: {"model": ErrorRead}, 409: {"model": ErrorRead}})
async def update_business(body: BusinessUpdate, user: OwnerUser, db: DbSession) -> BusinessRead:
    """The owner changes the business's name, address, time zone and booking rules."""
    business = await db.get_one(Business, user.business_id)
    changes = body.model_dump(exclude_unset=True, exclude_none=True)
    if "slug" in changes and changes["slug"] != business.slug:
        taken = await db.scalar(select(Business.id).where(Business.slug == changes["slug"]))
        if taken is not None or reserved(changes["slug"]):
            raise HTTPException(status.HTTP_409_CONFLICT, "slug_taken")
    if "accepted_methods" in changes:
        changes["accepted_methods"] = list(dict.fromkeys(changes["accepted_methods"]))
    if "gallery" in changes:
        changes["gallery"] = list(dict.fromkeys(url for url in changes["gallery"] if url))
    if body.posts is not None:
        # Newest first, with dates as text for the JSON column.
        changes["posts"] = [
            post.model_dump(mode="json")
            for post in sorted(body.posts, key=lambda post: post.date, reverse=True)
        ]
    if "amenities" in changes:
        changes["amenities"] = list(dict.fromkeys(changes["amenities"]))
    if body.finder is not None:
        wanted = {i for step in body.finder for answer in step.answers for i in answer.service_ids}
        found = set(
            await db.scalars(
                select(Service.id).where(Service.business_id == business.id, Service.id.in_(wanted))
            )
        )
        if wanted - found:
            raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
        changes["finder"] = [step.model_dump() for step in body.finder]
    if "tiktok" in changes:
        changes["tiktok"] = changes["tiktok"].lstrip("@")
    for field, value in changes.items():
        setattr(business, field, value)
    if "same_day_until" in body.model_fields_set:
        # Null opens same-day bookings all day again.
        business.same_day_until = body.same_day_until
    if "online_paused" in changes:
        # A pause takes the end date sent with it, or none; opening again clears it.
        business.online_paused_until = body.online_paused_until if body.online_paused else None
    if {"birthday_greeting", "birthday_message", "timezone", "name"} & changes.keys():
        # The greetings waiting to go out follow the new settings.
        await db.execute(
            update(Notification)
            .where(
                Notification.business_id == business.id,
                Notification.kind == NotificationKind.BIRTHDAY,
                Notification.send_at > now(),
                Notification.cancelled.is_(False),
            )
            .values(cancelled=True)
        )
        await refresh_birthdays(db, business, now())
    await db.commit()
    return BusinessRead.model_validate(business)


@router.get("/closures")
async def list_closures(user: CurrentUser, db: DbSession) -> list[ClosureRead]:
    """Days or stretches the whole business is closed, earliest first."""
    items = await db.scalars(
        select(Closure).where(Closure.business_id == user.business_id).order_by(Closure.starts_at)
    )
    return [ClosureRead.model_validate(item) for item in items]


@router.post("/closures", status_code=status.HTTP_201_CREATED)
async def add_closure(body: ClosureCreate, user: CurrentUser, db: DbSession) -> ClosureRead:
    """Close the whole business for a stretch (a holiday, vacations). Bookings already in it
    stay; cancel them from the agenda if needed."""
    item = Closure(business_id=user.business_id, **body.model_dump(exclude={"request"}))
    db.add(item)
    await db.commit()
    return ClosureRead.model_validate(item)


@router.delete(
    "/closures/{closure_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    responses={404: {"model": ErrorRead}},
)
async def delete_closure(closure_id: int, user: CurrentUser, db: DbSession) -> None:
    result = await db.execute(
        delete(Closure).where(Closure.id == closure_id, Closure.business_id == user.business_id)
    )
    if result.rowcount == 0:  # type: ignore[attr-defined]
        raise HTTPException(status.HTTP_404_NOT_FOUND, "closure_not_found")
    await db.commit()


@router.get("/export.json", responses={403: {"model": ErrorRead}})
async def export_business(user: OwnerUser, db: DbSession) -> Response:
    """Everything the business keeps, as one JSON file to save: its settings, services,
    professionals, customers, bookings (the last 20.000), expenses and products."""
    business = await db.get_one(Business, user.business_id)
    services = await db.scalars(
        select(Service)
        .where(Service.business_id == business.id)
        .options(selectinload(Service.resources))
        .order_by(Service.sort_order, Service.id)
    )
    resources = await db.scalars(
        select(Resource).where(Resource.business_id == business.id).order_by(Resource.id)
    )
    customers = await db.scalars(
        select(Customer).where(Customer.business_id == business.id).order_by(Customer.id)
    )
    bookings = await db.scalars(
        select(Booking)
        .where(Booking.business_id == business.id)
        .options(
            selectinload(Booking.service),
            selectinload(Booking.resource),
            selectinload(Booking.customer),
        )
        .order_by(Booking.starts_at.desc())
        .limit(20_000)
    )
    expenses = await db.scalars(
        select(Expense).where(Expense.business_id == business.id).order_by(Expense.day)
    )
    products = await db.scalars(
        select(Product).where(Product.business_id == business.id).order_by(Product.id)
    )
    data = {
        "exported_at": now().isoformat(),
        "business": BusinessRead.model_validate(business).model_dump(mode="json"),
        "services": [
            {
                "id": s.id,
                "name": s.name,
                "description": s.description,
                "category": s.category,
                "duration_minutes": s.duration_minutes,
                "price_minor": s.price_minor,
                "is_active": s.is_active,
                "resource_ids": sorted(r.id for r in s.resources),
            }
            for s in services
        ],
        "resources": [
            {"id": r.id, "name": r.name, "kind": r.kind, "is_active": r.is_active}
            for r in resources
        ],
        "customers": [
            {
                "id": c.id,
                "full_name": c.full_name,
                "phone": c.phone,
                "email": c.email,
                "notes": c.notes,
                "tags": list(c.tags),
                "accepts_marketing": c.accepts_marketing,
                "created_at": c.created_at.isoformat(),
            }
            for c in customers
        ],
        "bookings": [BookingRead.model_validate(b).model_dump(mode="json") for b in bookings],
        "expenses": [ExpenseRead.model_validate(e).model_dump(mode="json") for e in expenses],
        "products": [ProductRead.model_validate(p).model_dump(mode="json") for p in products],
    }
    return Response(
        json.dumps(data, ensure_ascii=False),
        media_type="application/json",
        headers={"Content-Disposition": f'attachment; filename="turnos-{business.slug}.json"'},
    )
