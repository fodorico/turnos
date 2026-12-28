"""What a booking costs at a given time: the service's price, a price rule for that time, and
the extras the customer adds."""

from dataclasses import dataclass, field
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo

from fastapi import HTTPException, status
from sqlalchemy import or_, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Business, PriceRule, ResourcePrice, Service, ServiceExtra


@dataclass
class Pricing:
    """The price per person before any coupon: the service's, changed by a rule, plus extras."""

    base_minor: int
    adjustment_minor: int = 0
    rule: PriceRule | None = None
    extras: list[ServiceExtra] = field(default_factory=list)
    # The business's last-minute discount is part of the adjustment.
    last_minute: bool = False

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


async def resource_prices(db: AsyncSession, service_ids: list[int]) -> dict[tuple[int, int], int]:
    """The professionals' own prices for these services, by (service, resource)."""
    if not service_ids:
        return {}
    rows = await db.scalars(select(ResourcePrice).where(ResourcePrice.service_id.in_(service_ids)))
    return {(row.service_id, row.resource_id): row.price_minor for row in rows}


async def base_price(db: AsyncSession, service: Service, resource_id: int | None) -> int:
    """The service's price with that professional: their own price if they have one."""
    if resource_id is None:
        return service.price_minor
    own = await db.get(ResourcePrice, (service.id, resource_id))
    return own.price_minor if own is not None else service.price_minor


async def price_at(
    db: AsyncSession,
    business: Business,
    service: Service,
    starts_at: datetime | None,
    extras: list[ServiceExtra],
    resource_id: int | None = None,
    online_at: datetime | None = None,
) -> Pricing:
    """The price per person for a booking starting then (without a time, no rule applies), with
    the professional's own price when one is given and has it. Booked online at `online_at`,
    the business's last-minute discount applies too, on the price after the rule."""
    rule = (
        rule_at(await rules_for(db, business, service), business, starts_at)
        if starts_at is not None
        else None
    )
    base = await base_price(db, service, resource_id)
    change = adjustment(base, rule)
    late = (
        online_at is not None
        and starts_at is not None
        and business.last_minute_hours > 0
        and business.last_minute_percent > 0
        and starts_at - online_at <= timedelta(hours=business.last_minute_hours)
    )
    if late:
        change -= percent_of(base + change, business.last_minute_percent)
    early = (
        online_at is not None
        and starts_at is not None
        and business.early_percent > 0
        and business.early_days > 0
        and starts_at - online_at >= timedelta(days=business.early_days)
    )
    if early:
        change -= percent_of(base + change, business.early_percent)
    return Pricing(
        base_minor=base,
        adjustment_minor=change,
        rule=rule,
        extras=extras,
        last_minute=late,
    )


def virtual_extras(
    business: Business,
    service: Service,
    variant: int | None = None,
    zone: str = "",
    price_option: int | None = None,
) -> list[ServiceExtra]:
    """What the customer's choices add, as extras that go on the booking and its receipt: the
    version of the service, the zone's surcharge and the price they chose to pay. 422
    invalid_variant, invalid_zone or invalid_price_option for one the service doesn't have."""
    added: list[ServiceExtra] = []
    if variant is not None:
        if variant >= len(service.variants):
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_variant")
        chosen = service.variants[variant]
        added.append(
            ServiceExtra(
                id=0,
                name=str(chosen["name"]),
                price_minor=int(str(chosen.get("price_minor", 0))),
                minutes=int(str(chosen.get("minutes", 0))),
            )
        )
    if zone:
        found = next((z for z in business.zones if z.get("name") == zone), None)
        if found is None:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_zone")
        surcharge = int(str(found.get("surcharge_minor", 0)))
        if surcharge:
            added.append(ServiceExtra(id=0, name=f"Zona {zone}", price_minor=surcharge, minutes=0))
    if price_option is not None:
        if price_option not in service.price_options:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_price_option")
        more = price_option - service.price_minor
        if more > 0:
            added.append(ServiceExtra(id=0, name="Aporte elegido", price_minor=more, minutes=0))
    return added


def group_discount(service: Service, per_person_minor: int, seats: int) -> int:
    """The service's discount per person for a group of 2 or more."""
    if seats < 2 or service.group_discount_percent <= 0:
        return 0
    return percent_of(per_person_minor, service.group_discount_percent)


def percent_of(price_minor: int, percent: int) -> int:
    """That percent of the price, rounded half up to the minor unit."""
    return (price_minor * percent + 50) // 100
