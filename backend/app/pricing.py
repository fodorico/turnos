"""What a booking costs at a given time: the service's price, a price rule for that time, and
the extras the customer adds."""

from dataclasses import dataclass, field
from datetime import datetime
from zoneinfo import ZoneInfo

from fastapi import HTTPException, status
from sqlalchemy import or_, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Business, PriceRule, Service, ServiceExtra


@dataclass
class Pricing:
    """The price per person before any coupon: the service's, changed by a rule, plus extras."""

    base_minor: int
    adjustment_minor: int = 0
    rule: PriceRule | None = None
    extras: list[ServiceExtra] = field(default_factory=list)

    @property
    def extras_minor(self) -> int:
        return sum(extra.price_minor for extra in self.extras)

    @property
    def extra_minutes(self) -> int:
        return sum(extra.minutes for extra in self.extras)

    @property
    def per_person_minor(self) -> int:
        return self.base_minor + self.adjustment_minor + self.extras_minor

    def snapshot(self) -> list[dict[str, object]]:
        return [
            {"id": e.id, "name": e.name, "price_minor": e.price_minor, "minutes": e.minutes}
            for e in self.extras
        ]


async def rules_for(db: AsyncSession, business: Business, service: Service) -> list[PriceRule]:
    """The active rules that can apply to the service, its own first."""
    rows = await db.scalars(
        select(PriceRule)
        .where(
            PriceRule.business_id == business.id,
            PriceRule.is_active,
            or_(PriceRule.service_id == service.id, PriceRule.service_id.is_(None)),
        )
        .order_by(PriceRule.service_id.is_(None), PriceRule.id)
    )
    return list(rows)


def rule_at(rules: list[PriceRule], business: Business, starts_at: datetime) -> PriceRule | None:
    """The first rule for a booking starting then. The service's own rules come before the
    business's."""
    local = starts_at.astimezone(ZoneInfo(business.timezone))
    clock = local.time().replace(tzinfo=None)
    for rule in rules:
        if local.weekday() in rule.weekdays and rule.starts <= clock < rule.ends:
            return rule
    return None


def adjustment(price_minor: int, rule: PriceRule | None) -> int:
    """How much the rule changes the price, rounded half away from zero to the minor unit."""
    if rule is None:
        return 0
    change = price_minor * rule.percent
    return (abs(change) + 50) // 100 * (1 if change >= 0 else -1)


async def chosen_extras(db: AsyncSession, service: Service, ids: list[int]) -> list[ServiceExtra]:
    """The service's active extras with these ids, in the order given. 422 invalid_extra for one
    that isn't, and extra_time_class for extras with minutes on a group class."""
    if not ids:
        return []
    if len(set(ids)) != len(ids):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_extra")
    rows = await db.scalars(
        select(ServiceExtra).where(
            ServiceExtra.id.in_(ids), ServiceExtra.service_id == service.id, ServiceExtra.is_active
        )
    )
    found = {extra.id: extra for extra in rows}
    if len(found) != len(ids):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_extra")
    extras = [found[i] for i in ids]
    if service.capacity > 1 and any(extra.minutes for extra in extras):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "extra_time_class")
    return extras


async def price_at(
    db: AsyncSession,
    business: Business,
    service: Service,
    starts_at: datetime | None,
    extras: list[ServiceExtra],
) -> Pricing:
    """The price per person for a booking starting then (without a time, no rule applies)."""
    rule = (
        rule_at(await rules_for(db, business, service), business, starts_at)
        if starts_at is not None
        else None
    )
    return Pricing(
        base_minor=service.price_minor,
        adjustment_minor=adjustment(service.price_minor, rule),
        rule=rule,
        extras=extras,
    )
