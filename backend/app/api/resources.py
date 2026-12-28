from datetime import date, datetime
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import delete, select

from app.auth import CurrentUser, DbSession, OwnerUser
from app.models import Business, Resource, Role, SpecialHours, TimeOff, WorkingHours
from app.schemas import (
    ErrorRead,
    HoursRange,
    HoursReplace,
    ResourceCreate,
    ResourceRead,
    ResourceUpdate,
    SpecialDayRead,
    SpecialDayReplace,
    SpecialRange,
    TimeOffCreate,
    TimeOffRead,
)

router = APIRouter(prefix="/api/resources", tags=["resources"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}


async def owned_resource(db: DbSession, business_id: int, resource_id: int) -> Resource:
    resource = await db.scalar(
        select(Resource).where(Resource.id == resource_id, Resource.business_id == business_id)
    )
    if resource is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
    return resource


async def _read(db: DbSession, resource: Resource) -> ResourceRead:
    hours = await db.scalars(
        select(WorkingHours)
        .where(WorkingHours.resource_id == resource.id)
        .order_by(WorkingHours.weekday, WorkingHours.starts)
    )
    return ResourceRead(
        id=resource.id,
        name=resource.name,
        kind=resource.kind,
        is_active=resource.is_active,
        commission_percent=resource.commission_percent,
        bio=resource.bio,
        specialties=resource.specialties,
        color=resource.color,
        daily_limit=resource.daily_limit,
        weekly_limit=resource.weekly_limit,
        phone=resource.phone,
        available_from=resource.available_from,
        available_until=resource.available_until,
        monthly_goal_minor=resource.monthly_goal_minor,
        instagram=resource.instagram,
        daily_minutes=resource.daily_minutes,
        languages=resource.languages,
        portfolio=resource.portfolio,
        notify_new=resource.notify_new,
        hourly_rate_minor=resource.hourly_rate_minor,
        chair_rent_minor=resource.chair_rent_minor,
        online=resource.online,
        photo_url=resource.photo_url,
        cleanup_minutes=resource.cleanup_minutes,
        location_id=resource.location_id,
        hours=[HoursRange.model_validate(item) for item in hours],
    )


@router.get("")
async def list_resources(user: CurrentUser, db: DbSession) -> list[ResourceRead]:
    resources = await db.scalars(
        select(Resource).where(Resource.business_id == user.business_id).order_by(Resource.id)
    )
    return [await _read(db, resource) for resource in resources]


@router.post("", status_code=status.HTTP_201_CREATED)
async def create_resource(body: ResourceCreate, user: OwnerUser, db: DbSession) -> ResourceRead:
    """A professional, court, room or anything else a booking takes up."""
    resource = Resource(
        business_id=user.business_id,
        name=body.name,
        kind=body.kind,
        commission_percent=body.commission_percent,
        bio=body.bio,
        specialties=list(dict.fromkeys(body.specialties)),
        daily_minutes=body.daily_minutes,
        languages=body.languages,
        portfolio=body.portfolio,
        notify_new=body.notify_new,
        hourly_rate_minor=body.hourly_rate_minor,
        chair_rent_minor=body.chair_rent_minor,
    )
    db.add(resource)
    await db.commit()
    return await _read(db, resource)


@router.patch("/{resource_id}", responses=NOT_FOUND)
async def update_resource(
    resource_id: int, body: ResourceUpdate, user: OwnerUser, db: DbSession
) -> ResourceRead:
    """Rename it, set its commission or its few words for the booking page, or turn it off; an
    inactive resource takes no new bookings."""
    resource = await owned_resource(db, user.business_id, resource_id)
    for field, value in body.model_dump(exclude_unset=True, exclude_none=True).items():
        setattr(resource, field, value)
    for field in ("available_from", "available_until"):
        # Null opens that end again.
        if field in body.model_fields_set:
            setattr(resource, field, getattr(body, field))
    await db.commit()
    return await _read(db, resource)


@router.put("/{resource_id}/hours", responses=NOT_FOUND)
async def replace_hours(
    resource_id: int, body: HoursReplace, user: OwnerUser, db: DbSession
) -> ResourceRead:
    """Replace the resource's weekly hours with these ranges. Bookings already made stay."""
    resource = await owned_resource(db, user.business_id, resource_id)
    await db.execute(delete(WorkingHours).where(WorkingHours.resource_id == resource.id))
    db.add_all(WorkingHours(resource_id=resource.id, **item.model_dump()) for item in body.hours)
    await db.commit()
    return await _read(db, resource)


@router.get("/{resource_id}/special-days", responses=NOT_FOUND)
async def list_special_days(
    resource_id: int, user: CurrentUser, db: DbSession
) -> list[SpecialDayRead]:
    """The dates from today on with their own hours, earliest first."""
    resource = await owned_resource(db, user.business_id, resource_id)
    business = await db.get_one(Business, user.business_id)
    today = datetime.now(ZoneInfo(business.timezone)).date()
    items = await db.scalars(
        select(SpecialHours)
        .where(SpecialHours.resource_id == resource.id, SpecialHours.day >= today)
        .order_by(SpecialHours.day, SpecialHours.starts)
    )
    days: dict[date, list[SpecialRange]] = {}
    for item in items:
        days.setdefault(item.day, []).append(SpecialRange.model_validate(item))
    return [SpecialDayRead(day=day, hours=hours) for day, hours in days.items()]


@router.put("/{resource_id}/special-days/{day}", responses=NOT_FOUND)
async def replace_special_day(
    resource_id: int, day: date, body: SpecialDayReplace, user: OwnerUser, db: DbSession
) -> list[SpecialDayRead]:
    """Give that date its own hours, replacing the weekly ones that day; an empty list goes back
    to the weekly hours. Bookings already made stay. Returns the list."""
    resource = await owned_resource(db, user.business_id, resource_id)
    await db.execute(
        delete(SpecialHours).where(SpecialHours.resource_id == resource.id, SpecialHours.day == day)
    )
    db.add_all(
        SpecialHours(resource_id=resource.id, day=day, starts=item.starts, ends=item.ends)
        for item in body.hours
    )
    await db.commit()
    return await list_special_days(resource_id, user, db)


@router.get("/{resource_id}/time-off", responses=NOT_FOUND)
async def list_time_off(resource_id: int, user: CurrentUser, db: DbSession) -> list[TimeOffRead]:
    resource = await owned_resource(db, user.business_id, resource_id)
    items = await db.scalars(
        select(TimeOff).where(TimeOff.resource_id == resource.id).order_by(TimeOff.starts_at)
    )
    return [TimeOffRead.model_validate(item) for item in items]


@router.post("/{resource_id}/time-off", status_code=status.HTTP_201_CREATED, responses=NOT_FOUND)
async def add_time_off(
    resource_id: int, body: TimeOffCreate, user: CurrentUser, db: DbSession
) -> TimeOffRead:
    """Block a stretch (a holiday, a day off). Bookings already in it stay; cancel them from the
    agenda if needed."""
    resource = await owned_resource(db, user.business_id, resource_id)
    item = TimeOff(
        resource_id=resource.id,
        **body.model_dump(exclude={"request"}),
        # A request waits for the owner; the owner's own time off is set at once.
        pending=body.request and user.role != Role.OWNER,
    )
    db.add(item)
    await db.commit()
    return TimeOffRead.model_validate(item)


@router.post("/{resource_id}/time-off/{time_off_id}/approve", responses=NOT_FOUND)
async def approve_time_off(
    resource_id: int, time_off_id: int, user: OwnerUser, db: DbSession
) -> TimeOffRead:
    """The owner approves time off someone asked for: from now on it blocks those times."""
    resource = await owned_resource(db, user.business_id, resource_id)
    item = await db.scalar(
        select(TimeOff).where(TimeOff.id == time_off_id, TimeOff.resource_id == resource.id)
    )
    if item is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "time_off_not_found")
    item.pending = False
    await db.commit()
    return TimeOffRead.model_validate(item)


@router.delete(
    "/{resource_id}/time-off/{time_off_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    responses=NOT_FOUND,
)
async def delete_time_off(
    resource_id: int, time_off_id: int, user: CurrentUser, db: DbSession
) -> None:
    resource = await owned_resource(db, user.business_id, resource_id)
    result = await db.execute(
        delete(TimeOff).where(TimeOff.id == time_off_id, TimeOff.resource_id == resource.id)
    )
    if result.rowcount == 0:  # type: ignore[attr-defined]
        raise HTTPException(status.HTTP_404_NOT_FOUND, "time_off_not_found")
    await db.commit()
