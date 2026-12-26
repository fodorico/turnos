from fastapi import APIRouter, HTTPException, status
from sqlalchemy import delete, select

from app.auth import CurrentUser, DbSession, OwnerUser
from app.models import Resource, TimeOff, WorkingHours
from app.schemas import (
    ErrorRead,
    HoursRange,
    HoursReplace,
    ResourceCreate,
    ResourceRead,
    ResourceUpdate,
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
    resource = Resource(business_id=user.business_id, name=body.name, kind=body.kind)
    db.add(resource)
    await db.commit()
    return await _read(db, resource)


@router.patch("/{resource_id}", responses=NOT_FOUND)
async def update_resource(
    resource_id: int, body: ResourceUpdate, user: OwnerUser, db: DbSession
) -> ResourceRead:
    """Rename it, set its commission, or turn it off; an inactive resource takes no new
    bookings."""
    resource = await owned_resource(db, user.business_id, resource_id)
    for field, value in body.model_dump(exclude_unset=True, exclude_none=True).items():
        setattr(resource, field, value)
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
    item = TimeOff(resource_id=resource.id, **body.model_dump())
    db.add(item)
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
