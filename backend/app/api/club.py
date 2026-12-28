"""The panel's memberships, fees owed, supplies of each service, formulas and files of a
customer, links that work once, the walk-in line's tools and the owner's new reports. Payments
stay simulated: what's recorded is what the team says it took at the counter."""

import base64
import binascii
import secrets
from collections import Counter, defaultdict
from datetime import UTC, date, datetime, time, timedelta
from itertools import pairwise
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, Response, status
from sqlalchemy import func, select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.auth import AppSettings, CurrentUser, DbSession, OwnerUser
from app.availability import day_bounds
from app.bookings import active_resource_ids, expire_holds, free_slots, now
from app.club import (
    add_months,
    included_left,
    local_day,
    renew_memberships,
)
from app.models import (
    ACTIVE_STATUSES,
    ActivityAction,
    Booking,
    BookingStatus,
    Business,
    CancelledBy,
    Closure,
    CounterPayment,
    Customer,
    CustomerCharge,
    CustomerFile,
    CustomerFormula,
    Expense,
    Membership,
    MembershipPlan,
    NotificationKind,
    OneTimeLink,
    OtherIncome,
    Product,
    QueueEntry,
    QueueStatus,
    Resource,
    Service,
    ServiceSupply,
    TimeClock,
    TimeOff,
    User,
    WorkingHours,
)
from app.notify import booking_changed, queue, staff_message
from app.schemas import (
    AtRiskReport,
    AtRiskRow,
    ChargePay,
    ChargeRead,
    ChargeReport,
    ClubFlags,
    CustomerClub,
    DayRestClose,
    ErrorRead,
    FileRead,
    FileUpload,
    FormulaCreate,
    FormulaRead,
    FoundSlot,
    FreeNow,
    HourAmount,
    LinkCreate,
    LinkRead,
    MarginRow,
    MembershipCreate,
    MembershipRead,
    MonthOutlook,
    NamedAmount,
    OtherIncomeRead,
    PlanCreate,
    PlanRead,
    PlanUpdate,
    QueueAdd,
    QueueEntryRead,
    QueueReport,
    RateRow,
    ResourceNotice,
    SentCount,
    ShoppingRow,
    SuppliesReplace,
    SupplyRead,
    TeamPayRow,
    WeekdayHours,
)
from app.walkins import arrange, new_entry, notify_next, today_entries

router = APIRouter(tags=["club"])

NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}
MAX_FILE_BYTES = 2 * 1024 * 1024
MAX_FILES = 20


async def _business(db: AsyncSession, user: User) -> Business:
    return await db.get_one(Business, user.business_id)


async def _customer(db: AsyncSession, user: User, customer_id: int) -> Customer:
    customer = await db.scalar(
        select(Customer).where(Customer.id == customer_id, Customer.business_id == user.business_id)
    )
    if customer is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    return customer


def _month(month: date | None, business: Business) -> tuple[date, date]:
    first = (month or local_day(business, now())).replace(day=1)
    return first, add_months(first, 1)


# Membership plans


@router.get("/api/plans")
async def list_plans(user: CurrentUser, db: DbSession) -> list[PlanRead]:
    rows = await db.scalars(
        select(MembershipPlan)
        .where(MembershipPlan.business_id == user.business_id)
        .order_by(MembershipPlan.is_active.desc(), MembershipPlan.id)
    )
    return [PlanRead.model_validate(plan) for plan in rows]


@router.post("/api/plans", status_code=status.HTTP_201_CREATED)
async def create_plan(body: PlanCreate, user: OwnerUser, db: DbSession) -> PlanRead:
    plan = MembershipPlan(business_id=user.business_id, **body.model_dump())
    db.add(plan)
    await db.commit()
    return PlanRead.model_validate(plan)


@router.patch("/api/plans/{plan_id}", responses=NOT_FOUND)
async def update_plan(plan_id: int, body: PlanUpdate, user: OwnerUser, db: DbSession) -> PlanRead:
    plan = await db.scalar(
        select(MembershipPlan).where(
            MembershipPlan.id == plan_id, MembershipPlan.business_id == user.business_id
        )
    )
    if plan is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "plan_not_found")
    for field, value in body.model_dump(exclude_unset=True, exclude_none=True).items():
        setattr(plan, field, value)
    await db.commit()
    return PlanRead.model_validate(plan)


# Memberships


async def _membership_read(
    db: AsyncSession, business: Business, membership: Membership, plan: MembershipPlan, name: str
) -> MembershipRead:
    day = local_day(business, now())
    counts = membership.ended_at is None and membership.paused_at is None
    partner = (
        await db.get(Customer, membership.partner_customer_id)
        if membership.partner_customer_id
        else None
    )
    return MembershipRead(
        id=membership.id,
        customer_id=membership.customer_id,
        customer_name=name,
        plan_id=plan.id,
        plan_name=plan.name,
        price_minor=plan.price_minor,
        started_on=membership.started_on,
        renews_on=membership.renews_on,
        paused=membership.paused_at is not None,
        ended=membership.ended_at is not None,
        included_left=await included_left(db, business, membership, plan, day) if counts else 0,
        partner_id=membership.partner_customer_id,
        partner_name=partner.full_name if partner is not None else "",
    )


@router.get("/api/memberships")
async def list_memberships(user: CurrentUser, db: DbSession) -> list[MembershipRead]:
    """Every membership not ended, renewing those past their day first."""
    business = await _business(db, user)
    await renew_memberships(db, business, now())
    await db.commit()
    rows = await db.execute(
        select(Membership, MembershipPlan, Customer.full_name)
        .join(MembershipPlan, MembershipPlan.id == Membership.plan_id)
        .join(Customer, Customer.id == Membership.customer_id)
        .where(Membership.business_id == business.id, Membership.ended_at.is_(None))
        .order_by(Membership.renews_on, Membership.id)
    )
    return [await _membership_read(db, business, m, p, n) for m, p, n in rows]


@router.post(
    "/api/memberships",
    status_code=status.HTTP_201_CREATED,
    responses={**NOT_FOUND, 409: {"model": ErrorRead}},
)
async def create_membership(
    body: MembershipCreate, user: CurrentUser, db: DbSession
) -> MembershipRead:
    """Give a customer a plan; with `method`, the first month is recorded as paid at the
    counter. 409 already_member when they have one."""
    business = await _business(db, user)
    customer = await _customer(db, user, body.customer_id)
    plan = await db.scalar(
        select(MembershipPlan).where(
            MembershipPlan.id == body.plan_id,
            MembershipPlan.business_id == business.id,
            MembershipPlan.is_active.is_(True),
        )
    )
    if plan is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "plan_not_found")
    if await db.scalar(
        select(Membership.id).where(
            Membership.customer_id == customer.id, Membership.ended_at.is_(None)
        )
    ):
        raise HTTPException(status.HTTP_409_CONFLICT, "already_member")
    start = body.started_on or local_day(business, now())
    membership = Membership(
        business_id=business.id,
        customer_id=customer.id,
        plan_id=plan.id,
        started_on=start,
        renews_on=add_months(start, 1),
    )
    db.add(membership)
    if body.method is not None and plan.price_minor > 0:
        db.add(
            OtherIncome(
                business_id=business.id,
                customer_id=customer.id,
                kind="membership",
                amount_minor=plan.price_minor,
                method=body.method,
                note=plan.name,
            )
        )
    await db.commit()
    return await _membership_read(db, business, membership, plan, customer.full_name)


@router.post("/api/memberships/{membership_id}/{action}", responses=NOT_FOUND)
async def change_membership(
    membership_id: int, action: str, user: CurrentUser, db: DbSession
) -> MembershipRead:
    """`pause` stops it counting (no renewal), `resume` starts it again and `end` finishes it."""
    business = await _business(db, user)
    membership = await db.scalar(
        select(Membership).where(
            Membership.id == membership_id, Membership.business_id == business.id
        )
    )
    if membership is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "membership_not_found")
    at = now()
    if action == "pause":
        membership.paused_at = membership.paused_at or at
    elif action == "resume":
        if membership.paused_at is not None:
            today = local_day(business, at)
            paused_days = (today - local_day(business, membership.paused_at)).days
            membership.renews_on = max(today, membership.renews_on + timedelta(days=paused_days))
        membership.paused_at = None
    elif action == "end":
        membership.ended_at = membership.ended_at or at
    else:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    await db.commit()
    plan = await db.get_one(MembershipPlan, membership.plan_id)
    customer = await db.get_one(Customer, membership.customer_id)
    return await _membership_read(db, business, membership, plan, customer.full_name)


# Fees owed


def _charge_read(charge: CustomerCharge, name: str) -> ChargeRead:
    return ChargeRead(
        id=charge.id,
        customer_id=charge.customer_id,
        customer_name=name,
        booking_id=charge.booking_id,
        resource_id=charge.resource_id,
        kind=charge.kind.value,
        amount_minor=charge.amount_minor,
        staff_minor=charge.staff_minor,
        paid_at=charge.paid_at,
        waived_at=charge.waived_at,
        created_at=charge.created_at,
    )


@router.get("/api/charges")
async def list_charges(user: CurrentUser, db: DbSession, pending: bool = True) -> list[ChargeRead]:
    """The fees for cancelling late and not coming, newest first; `pending` keeps those owed."""
    query = (
        select(CustomerCharge, Customer.full_name)
        .join(Customer, Customer.id == CustomerCharge.customer_id)
        .where(CustomerCharge.business_id == user.business_id)
        .order_by(CustomerCharge.created_at.desc(), CustomerCharge.id.desc())
        .limit(300)
    )
    if pending:
        query = query.where(CustomerCharge.paid_at.is_(None), CustomerCharge.waived_at.is_(None))
    return [_charge_read(charge, name) for charge, name in (await db.execute(query))]


async def _charge(db: AsyncSession, user: User, charge_id: int) -> CustomerCharge:
    charge = await db.scalar(
        select(CustomerCharge).where(
            CustomerCharge.id == charge_id, CustomerCharge.business_id == user.business_id
        )
    )
    if charge is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "charge_not_found")
    if charge.paid_at is not None or charge.waived_at is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "charge_closed")
    return charge


@router.post("/api/charges/{charge_id}/pay", responses={**NOT_FOUND, 409: {"model": ErrorRead}})
async def pay_charge(
    charge_id: int, body: ChargePay, user: CurrentUser, db: DbSession
) -> ChargeRead:
    """It was paid at the counter: it goes into the day's cash as other income."""
    charge = await _charge(db, user, charge_id)
    charge.paid_at = now()
    db.add(
        OtherIncome(
            business_id=user.business_id,
            customer_id=charge.customer_id,
            kind="charge",
            amount_minor=charge.amount_minor,
            method=body.method,
            note="Cargo por cancelar tarde"
            if charge.kind.value == "late_cancel"
            else "Cargo por no venir",
        )
    )
    await db.commit()
    customer = await db.get_one(Customer, charge.customer_id)
    return _charge_read(charge, customer.full_name)


@router.post("/api/charges/{charge_id}/waive", responses={**NOT_FOUND, 409: {"model": ErrorRead}})
async def waive_charge(charge_id: int, user: OwnerUser, db: DbSession) -> ChargeRead:
    charge = await _charge(db, user, charge_id)
    charge.waived_at = now()
    await db.commit()
    customer = await db.get_one(Customer, charge.customer_id)
    return _charge_read(charge, customer.full_name)


@router.get("/api/charges/report")
async def charges_report(user: OwnerUser, db: DbSession, month: date | None = None) -> ChargeReport:
    """The month's fees: added, paid, still owed and waived, and the professionals' part of
    those paid."""
    business = await _business(db, user)
    first, following = _month(month, business)
    tz = ZoneInfo(business.timezone)
    rows = list(
        await db.scalars(
            select(CustomerCharge).where(
                CustomerCharge.business_id == business.id,
                CustomerCharge.created_at >= day_bounds(first, tz)[0],
                CustomerCharge.created_at < day_bounds(following, tz)[0],
            )
        )
    )
    names = {
        r.id: r.name
        for r in await db.scalars(select(Resource).where(Resource.business_id == business.id))
    }
    staff: dict[int, list[int]] = defaultdict(lambda: [0, 0])
    for charge in rows:
        if charge.paid_at is not None and charge.resource_id is not None and charge.staff_minor:
            staff[charge.resource_id][0] += charge.staff_minor
            staff[charge.resource_id][1] += 1
    return ChargeReport(
        generated_minor=sum(c.amount_minor for c in rows),
        paid_minor=sum(c.amount_minor for c in rows if c.paid_at is not None),
        pending_minor=sum(
            c.amount_minor for c in rows if c.paid_at is None and c.waived_at is None
        ),
        waived_minor=sum(c.amount_minor for c in rows if c.waived_at is not None),
        count=len(rows),
        staff=[
            NamedAmount(name=names.get(rid, ""), amount_minor=a, count=n)
            for rid, (a, n) in staff.items()
        ],
    )


@router.get("/api/other-income")
async def list_other_income(
    user: CurrentUser, db: DbSession, day: date | None = None
) -> list[OtherIncomeRead]:
    """Debts and memberships paid at the counter on a local day (today by default)."""
    business = await _business(db, user)
    start, end = day_bounds(day or local_day(business, now()), ZoneInfo(business.timezone))
    rows = await db.scalars(
        select(OtherIncome)
        .where(
            OtherIncome.business_id == business.id,
            OtherIncome.created_at >= start,
            OtherIncome.created_at < end,
        )
        .order_by(OtherIncome.created_at)
    )
    return [OtherIncomeRead.model_validate(row) for row in rows]


# A customer's card


@router.get("/api/customers/{customer_id}/club", responses=NOT_FOUND)
async def customer_club(customer_id: int, user: CurrentUser, db: DbSession) -> CustomerClub:
    business = await _business(db, user)
    customer = await _customer(db, user, customer_id)
    row = (
        await db.execute(
            select(Membership, MembershipPlan)
            .join(MembershipPlan, MembershipPlan.id == Membership.plan_id)
            .where(Membership.customer_id == customer.id, Membership.ended_at.is_(None))
            .order_by(Membership.id.desc())
            .limit(1)
        )
    ).first()
    charges = [
        _charge_read(c, customer.full_name)
        for c in await db.scalars(
            select(CustomerCharge)
            .where(CustomerCharge.customer_id == customer.id)
            .order_by(CustomerCharge.created_at.desc())
            .limit(50)
        )
    ]
    return CustomerClub(
        membership=await _membership_read(db, business, row[0], row[1], customer.full_name)
        if row
        else None,
        debt_minor=sum(
            c.amount_minor for c in charges if c.paid_at is None and c.waived_at is None
        ),
        charges=charges,
        formulas=[
            FormulaRead.model_validate(f)
            for f in await db.scalars(
                select(CustomerFormula)
                .where(CustomerFormula.customer_id == customer.id)
                .order_by(CustomerFormula.created_at.desc())
            )
        ],
        files=[
            FileRead.model_validate(f)
            for f in await db.scalars(
                select(CustomerFile)
                .where(CustomerFile.customer_id == customer.id)
                .order_by(CustomerFile.created_at.desc())
            )
        ],
    )


@router.post(
    "/api/customers/{customer_id}/formulas",
    status_code=status.HTTP_201_CREATED,
    responses=NOT_FOUND,
)
async def add_formula(
    customer_id: int, body: FormulaCreate, user: CurrentUser, db: DbSession
) -> FormulaRead:
    customer = await _customer(db, user, customer_id)
    formula = CustomerFormula(business_id=user.business_id, customer_id=customer.id, text=body.text)
    db.add(formula)
    await db.commit()
    return FormulaRead.model_validate(formula)


@router.delete(
    "/api/formulas/{formula_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND
)
async def delete_formula(formula_id: int, user: CurrentUser, db: DbSession) -> None:
    formula = await db.scalar(
        select(CustomerFormula).where(
            CustomerFormula.id == formula_id, CustomerFormula.business_id == user.business_id
        )
    )
    if formula is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    await db.delete(formula)
    await db.commit()


SIGNATURES = {
    "image/jpeg": b"\xff\xd8\xff",
    "image/png": b"\x89PNG\r\n\x1a\n",
    "image/webp": b"RIFF",
    "application/pdf": b"%PDF",
}


@router.post(
    "/api/customers/{customer_id}/files",
    status_code=status.HTTP_201_CREATED,
    responses={**NOT_FOUND, 409: {"model": ErrorRead}, 422: {"model": ErrorRead}},
)
async def add_file(
    customer_id: int, body: FileUpload, user: CurrentUser, db: DbSession
) -> FileRead:
    """A picture (a before and after) or a PDF on the customer's card. 422 invalid_file when
    it isn't one or is over 2 MB; 409 too_many_files after 20."""
    customer = await _customer(db, user, customer_id)
    try:
        data = base64.b64decode(body.data, validate=True)
    except (binascii.Error, ValueError) as error:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_file") from error
    if not data or len(data) > MAX_FILE_BYTES or not data.startswith(SIGNATURES[body.content_type]):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_file")
    count = await db.scalar(
        select(func.count(CustomerFile.id)).where(CustomerFile.customer_id == customer.id)
    )
    if (count or 0) >= MAX_FILES:
        raise HTTPException(status.HTTP_409_CONFLICT, "too_many_files")
    file = CustomerFile(
        business_id=user.business_id,
        customer_id=customer.id,
        name=body.name,
        content_type=body.content_type,
        data=data,
    )
    db.add(file)
    await db.commit()
    return FileRead.model_validate(file)


async def _file(db: AsyncSession, user: User, file_id: int) -> CustomerFile:
    file = await db.scalar(
        select(CustomerFile).where(
            CustomerFile.id == file_id, CustomerFile.business_id == user.business_id
        )
    )
    if file is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    return file


@router.get("/api/customer-files/{file_id}", responses=NOT_FOUND)
async def get_file(file_id: int, user: CurrentUser, db: DbSession) -> Response:
    file = await _file(db, user, file_id)
    return Response(
        file.data,
        media_type=file.content_type,
        headers={"Cache-Control": "private, max-age=3600"},
    )


@router.delete(
    "/api/customer-files/{file_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND
)
async def delete_file(file_id: int, user: CurrentUser, db: DbSession) -> None:
    await db.delete(await _file(db, user, file_id))
    await db.commit()


@router.get("/api/club/flags")
async def club_flags(user: CurrentUser, db: DbSession) -> ClubFlags:
    """For the agenda's marks: who has a membership and who owes fees."""
    members = await db.scalars(
        select(Membership.customer_id).where(
            Membership.business_id == user.business_id,
            Membership.ended_at.is_(None),
            Membership.paused_at.is_(None),
        )
    )
    debts = await db.execute(
        select(CustomerCharge.customer_id, func.sum(CustomerCharge.amount_minor))
        .where(
            CustomerCharge.business_id == user.business_id,
            CustomerCharge.paid_at.is_(None),
            CustomerCharge.waived_at.is_(None),
        )
        .group_by(CustomerCharge.customer_id)
    )
    return ClubFlags(members=sorted(set(members)), debts={cid: int(total) for cid, total in debts})


# Supplies


async def _service(db: AsyncSession, user: User, service_id: int) -> Service:
    service = await db.scalar(
        select(Service)
        .where(Service.id == service_id, Service.business_id == user.business_id)
        .options(selectinload(Service.resources))
    )
    if service is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
    return service


async def _supplies(db: AsyncSession, service_id: int) -> list[SupplyRead]:
    rows = await db.execute(
        select(ServiceSupply, Product)
        .join(Product, Product.id == ServiceSupply.product_id)
        .where(ServiceSupply.service_id == service_id)
        .order_by(Product.name)
    )
    return [
        SupplyRead(
            product_id=product.id,
            name=product.name,
            quantity=supply.quantity,
            cost_minor=product.cost_minor * supply.quantity,
        )
        for supply, product in rows
    ]


@router.get("/api/services/{service_id}/supplies", responses=NOT_FOUND)
async def list_supplies(service_id: int, user: CurrentUser, db: DbSession) -> list[SupplyRead]:
    await _service(db, user, service_id)
    return await _supplies(db, service_id)


@router.put(
    "/api/services/{service_id}/supplies", responses={**NOT_FOUND, 422: {"model": ErrorRead}}
)
async def replace_supplies(
    service_id: int, body: SuppliesReplace, user: OwnerUser, db: DbSession
) -> list[SupplyRead]:
    """What one visit of the service uses up; replaces the list. 422 invalid_product."""
    service = await _service(db, user, service_id)
    ids = {item.product_id for item in body.items}
    found = set(
        await db.scalars(
            select(Product.id).where(Product.id.in_(ids), Product.business_id == user.business_id)
        )
    )
    if found != ids:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_product")
    for old in await db.scalars(
        select(ServiceSupply).where(ServiceSupply.service_id == service.id)
    ):
        await db.delete(old)
    await db.flush()
    for item in body.items:
        db.add(
            ServiceSupply(service_id=service.id, product_id=item.product_id, quantity=item.quantity)
        )
    await db.commit()
    return await _supplies(db, service.id)


@router.get("/api/reports/margins")
async def margins(user: OwnerUser, db: DbSession) -> list[MarginRow]:
    """Each active service's price, what its supplies cost and what's left."""
    services = list(
        await db.scalars(
            select(Service)
            .where(Service.business_id == user.business_id, Service.is_active.is_(True))
            .order_by(Service.name)
        )
    )
    costs: dict[int, int] = defaultdict(int)
    for supply, cost in await db.execute(
        select(ServiceSupply, Product.cost_minor)
        .join(Product, Product.id == ServiceSupply.product_id)
        .where(ServiceSupply.service_id.in_([s.id for s in services]))
    ):
        costs[supply.service_id] += cost * supply.quantity
    return [
        MarginRow(
            service_id=s.id,
            name=s.name,
            price_minor=s.price_minor,
            supplies_minor=costs[s.id],
            margin_minor=s.price_minor - costs[s.id],
        )
        for s in services
    ]


@router.get("/api/reports/supplies-used")
async def supplies_used(
    user: OwnerUser, db: DbSession, month: date | None = None
) -> list[NamedAmount]:
    """The supplies the month's attended visits used, with what they cost."""
    business = await _business(db, user)
    first, following = _month(month, business)
    tz = ZoneInfo(business.timezone)
    visits = Counter(
        await db.scalars(
            select(Booking.service_id).where(
                Booking.business_id == business.id,
                Booking.status == BookingStatus.COMPLETED,
                Booking.starts_at >= day_bounds(first, tz)[0],
                Booking.starts_at < day_bounds(following, tz)[0],
            )
        )
    )
    used: dict[str, list[int]] = defaultdict(lambda: [0, 0])
    for supply, product in await db.execute(
        select(ServiceSupply, Product)
        .join(Product, Product.id == ServiceSupply.product_id)
        .where(ServiceSupply.service_id.in_(list(visits)))
    ):
        units = supply.quantity * visits[supply.service_id]
        used[product.name][0] += units * product.cost_minor
        used[product.name][1] += units
    return [
        NamedAmount(name=name, amount_minor=a, count=n)
        for name, (a, n) in sorted(used.items(), key=lambda item: -item[1][1])
    ]


@router.get("/api/products/shopping-list")
async def shopping_list(user: CurrentUser, db: DbSession) -> list[ShoppingRow]:
    """Products counted that are at or under their warning level, with how many to buy to get
    back to twice that level."""
    rows = await db.scalars(
        select(Product)
        .where(
            Product.business_id == user.business_id,
            Product.is_active.is_(True),
            Product.stock.is_not(None),
            Product.low_stock_at > 0,
            Product.stock <= Product.low_stock_at,
        )
        .order_by(Product.supplier, Product.name)
    )
    return [
        ShoppingRow(
            product_id=p.id,
            name=p.name,
            stock=p.stock or 0,
            low_stock_at=p.low_stock_at,
            suggested=max(1, p.low_stock_at * 2 - (p.stock or 0)),
            supplier=p.supplier,
            supplier_phone=p.supplier_phone,
        )
        for p in rows
    ]


# Links that work once


def _new_code() -> str:
    return secrets.token_hex(5).upper()


@router.get("/api/links")
async def list_links(user: CurrentUser, db: DbSession) -> list[LinkRead]:
    rows = await db.scalars(
        select(OneTimeLink)
        .where(OneTimeLink.business_id == user.business_id)
        .order_by(OneTimeLink.created_at.desc())
        .limit(100)
    )
    return [LinkRead.model_validate(row) for row in rows]


@router.post("/api/links", status_code=status.HTTP_201_CREATED, responses=NOT_FOUND)
async def create_link(body: LinkCreate, user: CurrentUser, db: DbSession) -> LinkRead:
    if body.service_id is not None:
        await _service(db, user, body.service_id)
    link = OneTimeLink(
        business_id=user.business_id,
        code=_new_code(),
        label=body.label,
        service_id=body.service_id,
    )
    db.add(link)
    await db.commit()
    return LinkRead.model_validate(link)


@router.delete("/api/links/{link_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND)
async def delete_link(link_id: int, user: CurrentUser, db: DbSession) -> None:
    link = await db.scalar(
        select(OneTimeLink).where(
            OneTimeLink.id == link_id, OneTimeLink.business_id == user.business_id
        )
    )
    if link is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    await db.delete(link)
    await db.commit()


# Finding a time


@router.get("/api/club/find-slots", responses=NOT_FOUND)
async def find_slots(
    user: CurrentUser,
    db: DbSession,
    service_id: int,
    resource_id: int | None = None,
    count: Annotated[int, Query(ge=1, le=20)] = 5,
) -> list[FoundSlot]:
    """The next free times for a service (with one professional, or anyone), over 60 days."""
    business = await _business(db, user)
    service = await _service(db, user, service_id)
    at = now()
    await expire_holds(db, at)
    ids = active_resource_ids(service, resource_id)
    names = {
        r.id: r.name
        for r in await db.scalars(select(Resource).where(Resource.business_id == business.id))
    }
    found: list[FoundSlot] = []
    day = local_day(business, at)
    for offset in range(60):
        slots = await free_slots(db, business, service, day + timedelta(days=offset), ids, at)
        for start in sorted(slots):
            if start <= at:
                continue
            free = slots[start]
            found.append(
                FoundSlot(
                    starts_at=start, resource_id=free[0], resource_name=names.get(free[0], "")
                )
            )
            if len(found) >= count:
                return found
    return found


# The day


@router.post("/api/club/close-rest", responses={403: {"model": ErrorRead}})
async def close_rest_of_day(
    body: DayRestClose, user: OwnerUser, db: DbSession, settings: AppSettings
) -> SentCount:
    """Close from now to the end of today: the bookings still to come are cancelled (each
    customer hears it, simulated, and a paid deposit is marked to give back) and nobody books
    the rest of the day."""
    business = await _business(db, user)
    at = now()
    await expire_holds(db, at)
    tz = ZoneInfo(business.timezone)
    _, end = day_bounds(local_day(business, at), tz)
    bookings = list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == business.id,
                Booking.starts_at >= at,
                Booking.starts_at < end,
                Booking.status.in_(ACTIVE_STATUSES),
            )
        )
    )
    for booking in bookings:
        before = booking.status
        booking.status = BookingStatus.CANCELLED
        booking.cancelled_by = CancelledBy.BUSINESS
        booking.cancel_reason = body.reason
        booking.hold_expires_at = None
        booking.refund_due = booking.deposit_paid
        await booking_changed(db, settings, booking, before, at)
    db.add(Closure(business_id=business.id, starts_at=at, ends_at=end, reason=body.reason))
    await db.commit()
    return SentCount(sent=len(bookings))


@router.post("/api/club/notify-resource", responses={**NOT_FOUND, 422: {"model": ErrorRead}})
async def notify_resource_customers(
    body: ResourceNotice, user: CurrentUser, db: DbSession
) -> SentCount:
    """A message (simulated) to the customers booked with one professional for the rest of
    today: a delay, a change. 422 no_recipients when nobody is."""
    business = await _business(db, user)
    resource = await db.scalar(
        select(Resource).where(Resource.id == body.resource_id, Resource.business_id == business.id)
    )
    if resource is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
    at = now()
    _, end = day_bounds(local_day(business, at), ZoneInfo(business.timezone))
    bookings = await db.scalars(
        select(Booking).where(
            Booking.resource_id == resource.id,
            Booking.starts_at >= at - timedelta(hours=1),
            Booking.starts_at < end,
            Booking.status.in_(ACTIVE_STATUSES),
        )
    )
    seen: set[int] = set()
    for booking in bookings:
        if booking.customer_id in seen:
            continue
        seen.add(booking.customer_id)
        customer = await db.get_one(Customer, booking.customer_id)
        first = customer.full_name.split()[0] if customer.full_name else ""
        await queue(
            db,
            business,
            customer,
            NotificationKind.NOTICE,
            f"Hola {first}, un aviso de {business.name} sobre tu turno con {resource.name}: "
            f"{body.body}",
            at,
            booking,
        )
    if not seen:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "no_recipients")
    await db.commit()
    return SentCount(sent=len(seen))


# The walk-in line


@router.post("/api/queue", status_code=status.HTTP_201_CREATED)
async def add_to_queue(body: QueueAdd, user: CurrentUser, db: DbSession) -> QueueEntryRead:
    """Someone without a phone, written in by the team."""
    business = await _business(db, user)
    entry, _ = await new_entry(db, business, body.name, body.phone, body.preferential)
    await db.commit()
    return QueueEntryRead.model_validate(entry)


@router.post("/api/queue-tools/{action}", responses={404: {"model": ErrorRead}})
async def queue_tool(action: str, user: CurrentUser, db: DbSession) -> SentCount:
    """`close` stops people joining today, `open` lets them again, `next` calls whoever is
    first."""
    business = await _business(db, user)
    at = now()
    if action == "close":
        business.queue_closed_on = local_day(business, at)
    elif action == "open":
        business.queue_closed_on = None
    elif action == "next":
        waiting = [e for e in await arrange(db, business) if e.status == QueueStatus.WAITING]
        if not waiting:
            raise HTTPException(status.HTTP_404_NOT_FOUND, "queue_empty")
        entry = waiting[0]
        entry.status = QueueStatus.CALLED
        entry.called_at = at
        await staff_message(
            db,
            business,
            "queue_called",
            entry.phone,
            f"Hola {entry.name.split()[0]}, ¡te toca en {business.name}! Te esperamos.",
        )
        await notify_next(db, business)
    else:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "not_found")
    await db.commit()
    return SentCount(sent=1)


@router.get("/api/queue/report")
async def queue_report(
    user: CurrentUser, db: DbSession, days: Annotated[int, Query(ge=1, le=365)] = 30
) -> QueueReport:
    business = await _business(db, user)
    since = now() - timedelta(days=days)
    rows = list(
        await db.scalars(
            select(QueueEntry).where(
                QueueEntry.business_id == business.id, QueueEntry.created_at >= since
            )
        )
    )
    waits = [
        (e.called_at - e.created_at).total_seconds() / 60 for e in rows if e.called_at is not None
    ]
    return QueueReport(
        joined=len(rows),
        attended=sum(1 for e in rows if e.status == QueueStatus.DONE),
        left=sum(1 for e in rows if e.status == QueueStatus.LEFT),
        preferential=sum(1 for e in rows if e.preferential),
        average_wait_minutes=round(sum(waits) / len(waits), 1) if waits else None,
    )


@router.get("/api/queue/free-now")
async def free_now(user: CurrentUser, db: DbSession) -> list[FreeNow]:
    """Professionals with no booking right now, and when their next one starts today."""
    business = await _business(db, user)
    at = now()
    _, end = day_bounds(local_day(business, at), ZoneInfo(business.timezone))
    resources = list(
        await db.scalars(
            select(Resource)
            .where(Resource.business_id == business.id, Resource.is_active.is_(True))
            .order_by(Resource.id)
        )
    )
    bookings = list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == business.id,
                Booking.status.in_(ACTIVE_STATUSES),
                Booking.blocked_until > at,
                Booking.starts_at < end,
            )
        )
    )
    rows = []
    for resource in resources:
        own = [b for b in bookings if b.resource_id == resource.id]
        if any(b.starts_at <= at < b.blocked_until for b in own):
            continue
        upcoming = sorted(b.starts_at for b in own if b.starts_at > at)
        rows.append(
            FreeNow(
                resource_id=resource.id,
                name=resource.name,
                next_at=upcoming[0] if upcoming else None,
            )
        )
    return rows


@router.get("/api/queue/today")
async def queue_today(user: CurrentUser, db: DbSession) -> list[QueueEntryRead]:
    """Today's whole line, in its order, also those attended or gone."""
    business = await _business(db, user)
    return [QueueEntryRead.model_validate(e) for e in await today_entries(db, business)]


# Reports


@router.get("/api/reports/at-risk")
async def at_risk(user: OwnerUser, db: DbSession) -> AtRiskReport:
    """Regulars (2 visits or more) who are late for their next one: more than twice their usual
    days between visits (at least 30) since the last. What they spend per visit is what's at
    stake."""
    business = await _business(db, user)
    at = now()
    today = local_day(business, at)
    rows = await db.execute(
        select(Booking.customer_id, Booking.starts_at, Booking.price_minor)
        .where(
            Booking.business_id == business.id,
            Booking.status == BookingStatus.COMPLETED,
        )
        .order_by(Booking.customer_id, Booking.starts_at)
    )
    visits: dict[int, list[tuple[datetime, int]]] = defaultdict(list)
    for customer_id, starts_at, price in rows:
        visits[customer_id].append((starts_at, price))
    upcoming = set(
        await db.scalars(
            select(Booking.customer_id).where(
                Booking.business_id == business.id,
                Booking.starts_at > at,
                Booking.status.in_(ACTIVE_STATUSES),
            )
        )
    )
    found = []
    for customer_id, items in visits.items():
        if len(items) < 2 or customer_id in upcoming:
            continue
        days = [
            (local_day(business, b[0]) - local_day(business, a[0])).days for a, b in pairwise(items)
        ]
        usual = max(1, round(sum(days) / len(days)))
        last = local_day(business, items[-1][0])
        since = (today - last).days
        if since > max(30, usual * 2):
            found.append((customer_id, last, since, usual, len(items), sum(p for _, p in items)))
    names = {
        c.id: c
        for c in await db.scalars(select(Customer).where(Customer.id.in_([f[0] for f in found])))
    }
    customers = [
        AtRiskRow(
            customer_id=cid,
            name=names[cid].full_name,
            phone=names[cid].phone,
            last_visit=last,
            days_since=since,
            usual_days=usual,
            visits=count,
            average_minor=round(total / count),
        )
        for cid, last, since, usual, count, total in found
        if cid in names
    ]
    customers.sort(key=lambda row: -row.average_minor)
    return AtRiskReport(
        customers=customers[:200],
        revenue_at_risk_minor=sum(row.average_minor for row in customers),
    )


async def _recent(db: AsyncSession, business: Business, days: int) -> list[Booking]:
    at = now()
    return list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == business.id,
                Booking.starts_at >= at - timedelta(days=days),
                Booking.starts_at < at,
                Booking.status.in_((BookingStatus.COMPLETED, BookingStatus.NO_SHOW)),
            )
        )
    )


def _rates(groups: dict[str, list[Booking]]) -> list[RateRow]:
    rows = [
        RateRow(
            label=label,
            total=len(items),
            missed=sum(1 for b in items if b.status == BookingStatus.NO_SHOW),
            rate=round(sum(1 for b in items if b.status == BookingStatus.NO_SHOW) / len(items), 3),
        )
        for label, items in groups.items()
        if items
    ]
    return sorted(rows, key=lambda row: (-row.rate, row.label))


@router.get("/api/reports/no-shows")
async def no_show_rates(
    user: OwnerUser,
    db: DbSession,
    by: str = "service",
    days: Annotated[int, Query(ge=7, le=365)] = 90,
) -> list[RateRow]:
    """How often people don't come, by service or by hour of the day, over the last days."""
    business = await _business(db, user)
    tz = ZoneInfo(business.timezone)
    bookings = await _recent(db, business, days)
    groups: dict[str, list[Booking]] = defaultdict(list)
    if by == "hour":
        for b in bookings:
            groups[f"{b.starts_at.astimezone(tz).hour:02d}:00"].append(b)
    else:
        names = {
            s.id: s.name
            for s in await db.scalars(select(Service).where(Service.business_id == business.id))
        }
        for b in bookings:
            groups[names.get(b.service_id, "")].append(b)
    return _rates(groups)


@router.get("/api/reports/by-hour")
async def revenue_by_hour(
    user: OwnerUser, db: DbSession, days: Annotated[int, Query(ge=7, le=365)] = 90
) -> list[HourAmount]:
    """What attended visits brought in by local hour of the day."""
    business = await _business(db, user)
    tz = ZoneInfo(business.timezone)
    totals: dict[int, list[int]] = defaultdict(lambda: [0, 0])
    for b in await _recent(db, business, days):
        if b.status == BookingStatus.COMPLETED:
            hour = b.starts_at.astimezone(tz).hour
            totals[hour][0] += b.price_minor
            totals[hour][1] += 1
    return [HourAmount(hour=h, amount_minor=a, count=c) for h, (a, c) in sorted(totals.items())]


@router.get("/api/reports/low-demand")
async def low_demand(
    user: OwnerUser, db: DbSession, days: Annotated[int, Query(ge=7, le=365)] = 60
) -> list[NamedAmount]:
    """Active services by how few bookings they got in the last days, fewest first."""
    business = await _business(db, user)
    at = now()
    services = list(
        await db.scalars(
            select(Service).where(Service.business_id == business.id, Service.is_active.is_(True))
        )
    )
    counts = Counter(
        await db.scalars(
            select(Booking.service_id).where(
                Booking.business_id == business.id,
                Booking.created_at >= at - timedelta(days=days),
                Booking.status.not_in((BookingStatus.CANCELLED, BookingStatus.EXPIRED)),
            )
        )
    )
    rows = [
        NamedAmount(name=s.name, amount_minor=counts[s.id] * s.price_minor, count=counts[s.id])
        for s in services
    ]
    return sorted(rows, key=lambda row: (row.count, row.name))[:10]


@router.get("/api/reports/free-hours")
async def free_hours(user: OwnerUser, db: DbSession) -> list[WeekdayHours]:
    """The next 14 days by weekday: the team's hours still free and those booked, from each
    professional's weekly hours less their time off and the business's closures."""
    from app.api.insights import _open_minutes

    business = await _business(db, user)
    at = now()
    today = local_day(business, at)
    tz = ZoneInfo(business.timezone)
    start, end = day_bounds(today, tz)[0], day_bounds(today + timedelta(days=13), tz)[1]
    resources = list(
        await db.scalars(
            select(Resource).where(
                Resource.business_id == business.id, Resource.is_active.is_(True)
            )
        )
    )
    ranges: dict[int, dict[int, list[tuple[time, time]]]] = defaultdict(lambda: defaultdict(list))
    for resource_id, weekday, starts, ends in await db.execute(
        select(
            WorkingHours.resource_id,
            WorkingHours.weekday,
            WorkingHours.starts,
            WorkingHours.ends,
        ).where(WorkingHours.resource_id.in_([r.id for r in resources]))
    ):
        ranges[resource_id][weekday].append((starts, ends))
    off: dict[int, list[tuple[datetime, datetime]]] = defaultdict(list)
    for resource_id, a, b in await db.execute(
        select(TimeOff.resource_id, TimeOff.starts_at, TimeOff.ends_at).where(
            TimeOff.resource_id.in_([r.id for r in resources]),
            TimeOff.starts_at < end,
            TimeOff.ends_at > start,
            TimeOff.pending.is_(False),
        )
    ):
        off[resource_id].append((a, b))
    closed = [
        (a, b)
        for a, b in (
            await db.execute(
                select(Closure.starts_at, Closure.ends_at).where(
                    Closure.business_id == business.id,
                    Closure.starts_at < end,
                    Closure.ends_at > start,
                )
            )
        )
    ]
    busy = list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == business.id,
                Booking.status.in_(ACTIVE_STATUSES),
                Booking.starts_at >= start,
                Booking.starts_at < end,
            )
        )
    )
    free: dict[int, float] = defaultdict(float)
    booked: dict[int, float] = defaultdict(float)
    for offset in range(14):
        day = today + timedelta(days=offset)
        for resource in resources:
            own = [b for b in busy if b.resource_id == resource.id]
            blocked = off[resource.id] + closed + [(b.starts_at, b.ends_at) for b in own]
            taken = sum(
                (b.ends_at - b.starts_at).total_seconds() / 60
                for b in own
                if local_day(business, b.starts_at) == day
            )
            open_free = 0
            for opens, closes in ranges[resource.id][day.weekday()]:
                open_free += _open_minutes(
                    datetime.combine(day, opens, tzinfo=tz).astimezone(UTC),
                    datetime.combine(day, closes, tzinfo=tz).astimezone(UTC),
                    blocked,
                )
            booked[day.weekday()] += taken / 60
            free[day.weekday()] += open_free / 60
    return [
        WeekdayHours(weekday=d, free_hours=round(free[d], 1), booked_hours=round(booked[d], 1))
        for d in range(7)
        if free[d] or booked[d]
    ]


@router.get("/api/reports/team-pay")
async def team_pay(user: OwnerUser, db: DbSession, month: date | None = None) -> list[TeamPayRow]:
    """For each professional in the month: hours worked from the time clock, their pay by the
    hour, the rent of their chair, what they brought in and per hour worked, and their part
    of the fees paid."""
    business = await _business(db, user)
    first, following = _month(month, business)
    tz = ZoneInfo(business.timezone)
    start, end = day_bounds(first, tz)[0], day_bounds(following, tz)[0]
    at = now()
    resources = list(
        await db.scalars(
            select(Resource)
            .where(Resource.business_id == business.id, Resource.is_active.is_(True))
            .order_by(Resource.id)
        )
    )
    hours: dict[int, float] = defaultdict(float)
    for entry, resource_id in await db.execute(
        select(TimeClock, User.resource_id)
        .join(User, User.id == TimeClock.user_id)
        .where(
            TimeClock.business_id == business.id,
            TimeClock.in_at >= start,
            TimeClock.in_at < end,
        )
    ):
        if resource_id is None:
            continue
        hours[resource_id] += ((entry.out_at or min(at, end)) - entry.in_at).total_seconds() / 3600
    revenue: dict[int, int] = defaultdict(int)
    for resource_id, price in await db.execute(
        select(Booking.resource_id, Booking.price_minor).where(
            Booking.business_id == business.id,
            Booking.status == BookingStatus.COMPLETED,
            Booking.starts_at >= start,
            Booking.starts_at < end,
        )
    ):
        revenue[resource_id] += price
    fees: dict[int, int] = defaultdict(int)
    for resource_id, staff_minor in await db.execute(
        select(CustomerCharge.resource_id, CustomerCharge.staff_minor).where(
            CustomerCharge.business_id == business.id,
            CustomerCharge.paid_at >= start,
            CustomerCharge.paid_at < end,
        )
    ):
        if resource_id is not None:
            fees[resource_id] += staff_minor
    rows = []
    for r in resources:
        worked = round(hours[r.id], 2)
        rows.append(
            TeamPayRow(
                resource_id=r.id,
                name=r.name,
                hours_worked=worked,
                hourly_pay_minor=round(worked * r.hourly_rate_minor),
                chair_rent_minor=r.chair_rent_minor,
                revenue_minor=revenue[r.id],
                revenue_per_hour_minor=round(revenue[r.id] / worked) if worked > 0 else None,
                fees_minor=fees[r.id],
            )
        )
    return rows


@router.get("/api/reports/outlook")
async def month_outlook(user: OwnerUser, db: DbSession, month: date | None = None) -> MonthOutlook:
    """The month: what attended visits and the counter brought in, what's booked for the rest of
    it, the expenses, what's still missing to cover them and the members' monthly total."""
    business = await _business(db, user)
    first, following = _month(month, business)
    tz = ZoneInfo(business.timezone)
    start, end = day_bounds(first, tz)[0], day_bounds(following, tz)[0]
    at = now()
    earned = (
        await db.scalar(
            select(func.coalesce(func.sum(Booking.price_minor), 0)).where(
                Booking.business_id == business.id,
                Booking.status == BookingStatus.COMPLETED,
                Booking.starts_at >= start,
                Booking.starts_at < end,
            )
        )
        or 0
    )
    other = (
        await db.scalar(
            select(func.coalesce(func.sum(OtherIncome.amount_minor), 0)).where(
                OtherIncome.business_id == business.id,
                OtherIncome.created_at >= start,
                OtherIncome.created_at < end,
            )
        )
        or 0
    )
    ahead = (
        await db.scalar(
            select(func.coalesce(func.sum(Booking.price_minor), 0)).where(
                Booking.business_id == business.id,
                Booking.status.in_(ACTIVE_STATUSES),
                Booking.starts_at >= max(start, at),
                Booking.starts_at < end,
            )
        )
        or 0
    )
    expenses = list(
        await db.scalars(
            select(Expense).where(
                Expense.business_id == business.id,
                Expense.day >= first,
                Expense.day < following,
            )
        )
    )
    spent = sum(e.amount_minor for e in expenses)
    fixed = sum(e.amount_minor for e in expenses if e.fixed)
    await renew_memberships(db, business, at)
    members = (
        await db.execute(
            select(
                func.count(Membership.id), func.coalesce(func.sum(MembershipPlan.price_minor), 0)
            )
            .join(MembershipPlan, MembershipPlan.id == Membership.plan_id)
            .where(
                Membership.business_id == business.id,
                Membership.ended_at.is_(None),
                Membership.paused_at.is_(None),
            )
        )
    ).one()
    await db.commit()
    total = earned + other
    return MonthOutlook(
        month=first,
        earned_minor=total,
        booked_ahead_minor=ahead,
        expenses_minor=spent,
        fixed_expenses_minor=fixed,
        to_break_even_minor=max(0, spent - total),
        projected_minor=total + ahead,
        members=members[0],
        members_monthly_minor=int(members[1]),
    )


@router.get("/api/cash/tips-split")
async def tips_split(
    user: CurrentUser, db: DbSession, day: date | None = None
) -> list[NamedAmount]:
    """The day's tips by professional, with half of each shared tip to the other one."""
    business = await _business(db, user)
    start, end = day_bounds(day or local_day(business, now()), ZoneInfo(business.timezone))
    names = {
        r.id: r.name
        for r in await db.scalars(select(Resource).where(Resource.business_id == business.id))
    }
    tips: dict[int, int] = defaultdict(int)
    for payment in await db.scalars(
        select(CounterPayment).where(
            CounterPayment.business_id == business.id,
            CounterPayment.created_at >= start,
            CounterPayment.created_at < end,
            CounterPayment.tip_minor > 0,
        )
    ):
        if payment.tip_split_resource_id:
            half = payment.tip_minor // 2
            tips[payment.tip_split_resource_id] += half
            tips[payment.resource_id] += payment.tip_minor - half
        else:
            tips[payment.resource_id] += payment.tip_minor
    return [
        NamedAmount(name=names.get(rid, ""), amount_minor=amount) for rid, amount in tips.items()
    ]


__all__ = ["ActivityAction", "router"]
