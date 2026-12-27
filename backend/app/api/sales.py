"""What the business sells besides bookings: coupons, packages of sessions and gift cards.
Packages and gift cards are paid to the business directly; here they're recorded and used."""

import secrets
from datetime import timedelta

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import selectinload

from app.auth import CurrentUser, DbSession, OwnerUser
from app.bookings import now
from app.models import Coupon, Customer, CustomerPackage, GiftCard, Package, Service
from app.sales import normalize_code
from app.schemas import (
    ActiveUpdate,
    CouponBatch,
    CouponCreate,
    CouponRead,
    CustomerPackageRead,
    ErrorRead,
    ExpiringPackage,
    GiftCardCreate,
    GiftCardRead,
    PackageCreate,
    PackageRead,
    PackageSale,
)

router = APIRouter(tags=["sales"])

# No 0/O or 1/I, so a code read aloud or from paper is typed right.
CODE_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"


async def _check_services(db: DbSession, business_id: int, ids: list[int]) -> None:
    if not ids:
        return
    found = set(
        await db.scalars(
            select(Service.id).where(Service.business_id == business_id, Service.id.in_(ids))
        )
    )
    if found != set(ids):
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")


# Coupons


@router.get("/api/coupons")
async def list_coupons(user: CurrentUser, db: DbSession) -> list[CouponRead]:
    coupons = await db.scalars(
        select(Coupon).where(Coupon.business_id == user.business_id).order_by(Coupon.id.desc())
    )
    return [CouponRead.model_validate(item) for item in coupons]


@router.post(
    "/api/coupons",
    status_code=status.HTTP_201_CREATED,
    responses={403: {"model": ErrorRead}, 409: {"model": ErrorRead, "description": "code_taken"}},
)
async def create_coupon(body: CouponCreate, user: OwnerUser, db: DbSession) -> CouponRead:
    """A promo code, e.g. VERANO20 for 20% off. Codes are kept in capitals."""
    await _check_services(db, user.business_id, body.service_ids)
    coupon = Coupon(
        business_id=user.business_id,
        **body.model_dump(exclude={"code"}),
        code=normalize_code(body.code),
    )
    db.add(coupon)
    try:
        await db.commit()
    except IntegrityError:
        await db.rollback()
        raise HTTPException(status.HTTP_409_CONFLICT, "code_taken") from None
    return CouponRead.model_validate(coupon)


@router.post(
    "/api/coupons/batch",
    status_code=status.HTTP_201_CREATED,
    responses={403: {"model": ErrorRead}},
)
async def create_coupon_batch(
    body: CouponBatch, user: OwnerUser, db: DbSession
) -> list[CouponRead]:
    """Many one-use codes at once (PREFIX-XXXX), each good for one booking, to hand out on
    flyers or in a raffle. A code that already exists is skipped and another is made."""
    prefix = normalize_code(body.prefix)
    taken = set(
        await db.scalars(
            select(Coupon.code).where(
                Coupon.business_id == user.business_id, Coupon.code.startswith(f"{prefix}-")
            )
        )
    )
    made: list[Coupon] = []
    while len(made) < body.count:
        code = f"{prefix}-{''.join(secrets.choice(CODE_LETTERS) for _ in range(4))}"
        if code in taken:
            continue
        taken.add(code)
        made.append(
            Coupon(
                business_id=user.business_id,
                code=code,
                kind=body.kind,
                value=body.value,
                max_uses=1,
                valid_until=body.valid_until,
            )
        )
    db.add_all(made)
    await db.commit()
    return [CouponRead.model_validate(coupon) for coupon in made]


@router.patch(
    "/api/coupons/{coupon_id}", responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}}
)
async def update_coupon(
    coupon_id: int, body: ActiveUpdate, user: OwnerUser, db: DbSession
) -> CouponRead:
    coupon = await db.scalar(
        select(Coupon).where(Coupon.id == coupon_id, Coupon.business_id == user.business_id)
    )
    if coupon is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "coupon_not_found")
    coupon.is_active = body.is_active
    await db.commit()
    return CouponRead.model_validate(coupon)


# Packages


@router.get("/api/packages/expiring")
async def expiring_packages(
    user: CurrentUser, db: DbSession, days: int = 14
) -> list[ExpiringPackage]:
    """Customers' packages with sessions left that run out in the next `days` days (1 to 60),
    soonest first, so the business can remind them to use them."""
    days = max(1, min(60, days))
    at = now()
    rows = await db.execute(
        select(CustomerPackage, Customer.full_name, Customer.phone, Package.name)
        .join(Customer, Customer.id == CustomerPackage.customer_id)
        .join(Package, Package.id == CustomerPackage.package_id)
        .where(
            CustomerPackage.business_id == user.business_id,
            CustomerPackage.sessions_left > 0,
            CustomerPackage.expires_at > at,
            CustomerPackage.expires_at <= at + timedelta(days=days),
        )
        .order_by(CustomerPackage.expires_at, CustomerPackage.id)
    )
    return [
        ExpiringPackage(
            id=owned.id,
            customer_id=owned.customer_id,
            customer_name=name,
            customer_phone=phone,
            package_name=package_name,
            sessions_left=owned.sessions_left,
            expires_at=owned.expires_at,
        )
        for owned, name, phone, package_name in rows.all()
    ]


@router.get("/api/packages")
async def list_packages(user: CurrentUser, db: DbSession) -> list[PackageRead]:
    packages = await db.scalars(
        select(Package).where(Package.business_id == user.business_id).order_by(Package.id)
    )
    return [PackageRead.model_validate(item) for item in packages]


@router.post(
    "/api/packages", status_code=status.HTTP_201_CREATED, responses={403: {"model": ErrorRead}}
)
async def create_package(body: PackageCreate, user: OwnerUser, db: DbSession) -> PackageRead:
    """A bundle to sell, e.g. 8 classes for 30 days. No services listed means any service."""
    await _check_services(db, user.business_id, body.service_ids)
    package = Package(business_id=user.business_id, **body.model_dump())
    db.add(package)
    await db.commit()
    return PackageRead.model_validate(package)


@router.patch(
    "/api/packages/{package_id}", responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}}
)
async def update_package(
    package_id: int, body: ActiveUpdate, user: OwnerUser, db: DbSession
) -> PackageRead:
    package = await db.scalar(
        select(Package).where(Package.id == package_id, Package.business_id == user.business_id)
    )
    if package is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "package_not_found")
    package.is_active = body.is_active
    await db.commit()
    return PackageRead.model_validate(package)


async def _customer(db: DbSession, business_id: int, customer_id: int) -> Customer:
    customer = await db.scalar(
        select(Customer).where(Customer.id == customer_id, Customer.business_id == business_id)
    )
    if customer is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    return customer


def _owned_package(item: CustomerPackage) -> CustomerPackageRead:
    return CustomerPackageRead(
        id=item.id,
        package_id=item.package_id,
        name=item.package.name,
        sessions=item.package.sessions,
        sessions_left=item.sessions_left,
        expires_at=item.expires_at,
    )


@router.get("/api/customers/{customer_id}/packages", responses={404: {"model": ErrorRead}})
async def customer_packages(
    customer_id: int, user: CurrentUser, db: DbSession
) -> list[CustomerPackageRead]:
    """The customer's packages, newest first, with the sessions left."""
    await _customer(db, user.business_id, customer_id)
    items = await db.scalars(
        select(CustomerPackage)
        .where(CustomerPackage.customer_id == customer_id)
        .options(selectinload(CustomerPackage.package))
        .order_by(CustomerPackage.id.desc())
    )
    return [_owned_package(item) for item in items]


@router.post(
    "/api/customers/{customer_id}/packages",
    status_code=status.HTTP_201_CREATED,
    responses={404: {"model": ErrorRead}},
)
async def sell_package(
    customer_id: int, body: PackageSale, user: CurrentUser, db: DbSession
) -> CustomerPackageRead:
    """Record that the customer bought a package (paid to the business); from now on their
    online bookings can use its sessions."""
    customer = await _customer(db, user.business_id, customer_id)
    package = await db.scalar(
        select(Package).where(
            Package.id == body.package_id,
            Package.business_id == user.business_id,
            Package.is_active,
        )
    )
    if package is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "package_not_found")
    owned = CustomerPackage(
        business_id=user.business_id,
        customer_id=customer.id,
        package_id=package.id,
        sessions_left=package.sessions,
        expires_at=now() + timedelta(days=package.valid_days),
    )
    db.add(owned)
    await db.commit()
    await db.refresh(owned, ["package"])
    return _owned_package(owned)


# Gift cards


@router.get("/api/gift-cards")
async def list_gift_cards(user: CurrentUser, db: DbSession) -> list[GiftCardRead]:
    cards = await db.scalars(
        select(GiftCard)
        .where(GiftCard.business_id == user.business_id)
        .order_by(GiftCard.id.desc())
    )
    return [GiftCardRead.model_validate(item) for item in cards]


@router.post(
    "/api/gift-cards", status_code=status.HTTP_201_CREATED, responses={403: {"model": ErrorRead}}
)
async def create_gift_card(body: GiftCardCreate, user: OwnerUser, db: DbSession) -> GiftCardRead:
    """A gift card sold by the business, with a new code to hand over. Its balance pays
    deposits when the customer types the code; with services, only for those."""
    await _check_services(db, user.business_id, body.service_ids)
    for _ in range(5):
        code = "-".join("".join(secrets.choice(CODE_LETTERS) for _ in range(4)) for _ in range(3))
        card = GiftCard(
            business_id=user.business_id,
            code=normalize_code(code),
            amount_minor=body.amount_minor,
            balance_minor=body.amount_minor,
            recipient=body.recipient,
            message=body.message,
            expires_at=body.expires_at,
            service_ids=list(dict.fromkeys(body.service_ids)),
        )
        db.add(card)
        try:
            await db.commit()
        except IntegrityError:
            await db.rollback()
            continue
        return GiftCardRead.model_validate(card)
    raise HTTPException(status.HTTP_503_SERVICE_UNAVAILABLE, "try_again")


@router.patch(
    "/api/gift-cards/{card_id}", responses={403: {"model": ErrorRead}, 404: {"model": ErrorRead}}
)
async def update_gift_card(
    card_id: int, body: ActiveUpdate, user: OwnerUser, db: DbSession
) -> GiftCardRead:
    card = await db.scalar(
        select(GiftCard).where(GiftCard.id == card_id, GiftCard.business_id == user.business_id)
    )
    if card is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "gift_card_not_found")
    card.is_active = body.is_active
    await db.commit()
    return GiftCardRead.model_validate(card)
