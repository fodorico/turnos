from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select

from app.auth import CurrentUser, DbSession, OwnerUser
from app.models import Business
from app.schemas import BusinessRead, BusinessUpdate, ErrorRead

router = APIRouter(prefix="/api/business", tags=["business"])


@router.get("")
async def get_business(user: CurrentUser, db: DbSession) -> BusinessRead:
    return BusinessRead.model_validate(await db.get_one(Business, user.business_id))


@router.patch("", responses={403: {"model": ErrorRead}, 409: {"model": ErrorRead}})
async def update_business(body: BusinessUpdate, user: OwnerUser, db: DbSession) -> BusinessRead:
    """The owner changes the business's name, address, time zone and booking rules."""
    business = await db.get_one(Business, user.business_id)
    changes = body.model_dump(exclude_unset=True, exclude_none=True)
    if "slug" in changes and changes["slug"] != business.slug:
        taken = await db.scalar(select(Business.id).where(Business.slug == changes["slug"]))
        if taken is not None:
            raise HTTPException(status.HTTP_409_CONFLICT, "slug_taken")
    for field, value in changes.items():
        setattr(business, field, value)
    await db.commit()
    return BusinessRead.model_validate(business)
