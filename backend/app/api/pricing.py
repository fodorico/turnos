"""Extras customers can add to a service, and price rules: times that cost more or less."""

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select

from app.auth import CurrentUser, DbSession, OwnerUser
from app.models import PriceRule, Service, ServiceExtra
from app.schemas import (
    ActiveUpdate,
    ErrorRead,
    ExtraAdminRead,
    ExtraCreate,
    ExtraUpdate,
    PriceRuleCreate,
    PriceRuleRead,
)

router = APIRouter(tags=["pricing"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}


async def _service(db: DbSession, business_id: int, service_id: int) -> Service:
    service = await db.scalar(
        select(Service).where(Service.id == service_id, Service.business_id == business_id)
    )
    if service is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
    return service


def _no_time_in_class(service: Service, minutes: int) -> None:
    if service.capacity > 1 and minutes:
        # Everyone in a class starts and ends together.
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "extra_time_class")


@router.get("/api/services/{service_id}/extras", responses=NOT_FOUND)
async def list_extras(service_id: int, user: CurrentUser, db: DbSession) -> list[ExtraAdminRead]:
    await _service(db, user.business_id, service_id)
    extras = await db.scalars(
        select(ServiceExtra).where(ServiceExtra.service_id == service_id).order_by(ServiceExtra.id)
    )
    return [ExtraAdminRead.model_validate(item) for item in extras]


@router.post(
    "/api/services/{service_id}/extras",
    status_code=status.HTTP_201_CREATED,
    responses={**NOT_FOUND, 403: {"model": ErrorRead}, 422: {"model": ErrorRead}},
)
async def create_extra(
    service_id: int, body: ExtraCreate, user: OwnerUser, db: DbSession
) -> ExtraAdminRead:
    """An extra for the service, e.g. a hair wash for 5000 and 15 minutes more. A group class
    takes extras without minutes only (422 extra_time_class)."""
    service = await _service(db, user.business_id, service_id)
    _no_time_in_class(service, body.minutes)
    extra = ServiceExtra(business_id=user.business_id, service_id=service.id, **body.model_dump())
    db.add(extra)
    await db.commit()
    return ExtraAdminRead.model_validate(extra)


@router.patch(
    "/api/extras/{extra_id}",
    responses={**NOT_FOUND, 403: {"model": ErrorRead}, 422: {"model": ErrorRead}},
)
async def update_extra(
    extra_id: int, body: ExtraUpdate, user: OwnerUser, db: DbSession
) -> ExtraAdminRead:
    """Change an extra or turn it off. Bookings keep the extra as it was when booked."""
    extra = await db.scalar(
        select(ServiceExtra).where(
            ServiceExtra.id == extra_id, ServiceExtra.business_id == user.business_id
        )
    )
    if extra is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "extra_not_found")
    if body.minutes is not None:
        _no_time_in_class(await _service(db, user.business_id, extra.service_id), body.minutes)
    for key, value in body.model_dump(exclude_unset=True).items():
        if value is not None:
            setattr(extra, key, value)
    await db.commit()
    return ExtraAdminRead.model_validate(extra)


@router.get("/api/price-rules")
async def list_price_rules(user: CurrentUser, db: DbSession) -> list[PriceRuleRead]:
    rules = await db.scalars(
        select(PriceRule).where(PriceRule.business_id == user.business_id).order_by(PriceRule.id)
    )
    return [PriceRuleRead.model_validate(item) for item in rules]


@router.post(
    "/api/price-rules",
    status_code=status.HTTP_201_CREATED,
    responses={**NOT_FOUND, 403: {"model": ErrorRead}},
)
async def create_price_rule(body: PriceRuleCreate, user: OwnerUser, db: DbSession) -> PriceRuleRead:
    """Bookings that start then cost `percent` more (or less, when negative). A service's own
    rules come before the ones for every service; between two of the same kind, the older one
    applies."""
    if body.service_id is not None:
        await _service(db, user.business_id, body.service_id)
    rule = PriceRule(business_id=user.business_id, **body.model_dump())
    db.add(rule)
    await db.commit()
    return PriceRuleRead.model_validate(rule)


@router.patch("/api/price-rules/{rule_id}", responses={**NOT_FOUND, 403: {"model": ErrorRead}})
async def update_price_rule(
    rule_id: int, body: ActiveUpdate, user: OwnerUser, db: DbSession
) -> PriceRuleRead:
    """Turn a rule off or on. Bookings already made keep their price."""
    rule = await db.scalar(
        select(PriceRule).where(PriceRule.id == rule_id, PriceRule.business_id == user.business_id)
    )
    if rule is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "price_rule_not_found")
    rule.is_active = body.is_active
    await db.commit()
    return PriceRuleRead.model_validate(rule)
