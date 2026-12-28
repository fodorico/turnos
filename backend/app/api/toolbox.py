"""Tanda 121: a customer's own prices and lengths, family and level, time polls, purchase orders
and stock moves, more reports, saved segments and templates, payment links, partial refunds,
the daily checklist, copying hours, a booking's history, budgets by category, message previews
and the panel's search. Payments and messages are simulated, like the rest."""

import csv
import io
import re
import secrets
from collections import Counter, defaultdict
from datetime import UTC, date, datetime, timedelta
from typing import Annotated
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query, Request, Response, status
from sqlalchemy import func, or_, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.auth import AppSettings, CurrentUser, DbSession, OwnerUser
from app.availability import day_bounds
from app.bookings import customer_for, expire_holds, holds_time, now
from app.club import amount, local_day
from app.csvfile import csv_response
from app.models import (
    CODE_LETTERS,
    ActivityEntry,
    Booking,
    BookingStatus,
    Business,
    Campaign,
    CampaignTemplate,
    ChecklistItem,
    ChecklistTick,
    CounterMethod,
    Customer,
    CustomerCharge,
    CustomerServicePref,
    Expense,
    GiftCard,
    Notification,
    NotificationKind,
    OtherIncome,
    PayLink,
    PollVote,
    Product,
    PurchaseOrder,
    Resource,
    Review,
    SavedSegment,
    Service,
    ServiceExtra,
    StockMove,
    TimeOff,
    TimePoll,
    User,
    WorkingHours,
)
from app.notify import queue, staff_message
from app.schemas import (
    BookingRead,
    BudgetLine,
    BudgetRead,
    CampaignResult,
    ChecklistDay,
    ChecklistItemIn,
    ChecklistItemRead,
    ChecklistTickIn,
    CustomerExtrasRead,
    ErrorRead,
    FamilyLink,
    FamilyMember,
    GiftCardSoon,
    HistoryEntry,
    HoursCopy,
    IncompleteCustomer,
    MessagePreview,
    MoreReportsRead,
    NpsRead,
    OrderLineRead,
    PartialRefund,
    PayLinkIn,
    PayLinkPay,
    PayLinkRead,
    PollClose,
    PollClosed,
    PollCreate,
    PollOptionRead,
    PollRead,
    PollVoteIn,
    PollVoteRead,
    ProductImport,
    ProductImportRead,
    PublicPayLinkRead,
    PublicPollRead,
    PurchaseOrderIn,
    PurchaseOrderRead,
    ReasonTotal,
    RetentionMonth,
    RevenueByDay,
    SearchHit,
    SegmentIn,
    SegmentRead,
    ServicePrefIn,
    ServicePrefRead,
    StockAdjust,
    StockMoveRead,
    StockReportRead,
    TeamRank,
    TemplateIn,
    TemplateRead,
)

router = APIRouter(tags=["toolbox"])
NOT_FOUND: dict[int | str, dict[str, object]] = {404: {"model": ErrorRead}}
REASONS = {
    "sale": "Venta",
    "purchase": "Compra",
    "loss": "Pérdida",
    "breakage": "Rotura",
    "internal": "Uso interno",
    "count": "Recuento",
    "service": "Usado en un servicio",
    "undo": "Venta anulada",
    "other": "Otro",
}


def _code() -> str:
    return "".join(secrets.choice(CODE_LETTERS) for _ in range(8))


async def _business(db: AsyncSession, user: User) -> Business:
    return await db.get_one(Business, user.business_id)


async def _customer(db: AsyncSession, business_id: int, customer_id: int) -> Customer:
    found = await db.scalar(
        select(Customer).where(Customer.id == customer_id, Customer.business_id == business_id)
    )
    if found is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "customer_not_found")
    return found


# A customer's own length and price for a service


async def _pref_read(db: AsyncSession, pref: CustomerServicePref) -> ServicePrefRead:
    service = await db.get_one(Service, pref.service_id)
    customer = await db.get_one(Customer, pref.customer_id)
    return ServicePrefRead(
        service_id=service.id,
        service_name=service.name,
        customer_id=customer.id,
        customer_name=customer.full_name,
        duration_minutes=pref.duration_minutes,
        price_minor=pref.price_minor,
        list_duration_minutes=service.duration_minutes,
        list_price_minor=service.price_minor,
        note=pref.note,
    )


@router.put("/api/customers/{customer_id}/service-prefs/{service_id}", responses=NOT_FOUND)
async def set_service_pref(
    customer_id: int, service_id: int, body: ServicePrefIn, user: CurrentUser, db: DbSession
) -> ServicePrefRead | None:
    """The service's length or price for this customer; both empty removes it (null back)."""
    await _customer(db, user.business_id, customer_id)
    service = await db.scalar(
        select(Service).where(Service.id == service_id, Service.business_id == user.business_id)
    )
    if service is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "service_not_found")
    pref = await db.scalar(
        select(CustomerServicePref).where(
            CustomerServicePref.customer_id == customer_id,
            CustomerServicePref.service_id == service_id,
        )
    )
    if body.duration_minutes is None and body.price_minor is None:
        if pref is not None:
            await db.delete(pref)
            await db.commit()
        return None
    if pref is None:
        pref = CustomerServicePref(
            business_id=user.business_id, customer_id=customer_id, service_id=service_id
        )
        db.add(pref)
    pref.duration_minutes = body.duration_minutes
    pref.price_minor = body.price_minor
    pref.note = body.note
    await db.commit()
    return await _pref_read(db, pref)


async def own_terms(db: AsyncSession, service: Service, customer: Customer) -> list[ServiceExtra]:
    """The customer's own length and price for the service, as lines that change the booking's
    time and price (like the choices that add to it)."""
    pref = await db.scalar(
        select(CustomerServicePref).where(
            CustomerServicePref.customer_id == customer.id,
            CustomerServicePref.service_id == service.id,
        )
    )
    if pref is None:
        return []
    out = []
    if pref.duration_minutes is not None and pref.duration_minutes != service.duration_minutes:
        out.append(
            ServiceExtra(
                id=0,
                name="Tiempo propio",
                price_minor=0,
                minutes=pref.duration_minutes - service.duration_minutes,
            )
        )
    if pref.price_minor is not None and pref.price_minor != service.price_minor:
        out.append(
            ServiceExtra(
                id=0,
                name="Precio acordado",
                price_minor=pref.price_minor - service.price_minor,
                minutes=0,
            )
        )
    return out


@router.get("/api/service-prefs")
async def list_service_prefs(user: CurrentUser, db: DbSession) -> list[ServicePrefRead]:
    """Every customer with a length or price of their own, by name."""
    rows = await db.scalars(
        select(CustomerServicePref)
        .join(Customer, Customer.id == CustomerServicePref.customer_id)
        .where(CustomerServicePref.business_id == user.business_id)
        .order_by(Customer.full_name, CustomerServicePref.id)
        .limit(500)
    )
    return [await _pref_read(db, pref) for pref in rows]


# Family and level


def tier_of(business: Business, spent: int) -> tuple[str, int]:
    """The customer's level by what they spent in the last year, with its discount."""
    if business.tier_gold_minor > 0 and spent >= business.tier_gold_minor:
        return "gold", business.tier_gold_percent
    if business.tier_silver_minor > 0 and spent >= business.tier_silver_minor:
        return "silver", business.tier_silver_percent
    return "", 0


async def year_spent(db: AsyncSession, customer_id: int, at: datetime) -> int:
    return int(
        await db.scalar(
            select(func.coalesce(func.sum(Booking.price_minor), 0)).where(
                Booking.customer_id == customer_id,
                Booking.status == BookingStatus.COMPLETED,
                Booking.starts_at >= at - timedelta(days=365),
            )
        )
        or 0
    )


async def tier_percent_for(db: AsyncSession, business: Business, customer: Customer) -> int:
    if business.tier_silver_minor <= 0 and business.tier_gold_minor <= 0:
        return 0
    return tier_of(business, await year_spent(db, customer.id, now()))[1]


def _member(c: Customer) -> FamilyMember:
    return FamilyMember(id=c.id, full_name=c.full_name, phone=c.phone)


@router.get("/api/customers/{customer_id}/extras", responses=NOT_FOUND)
async def customer_extras(
    customer_id: int, user: CurrentUser, db: DbSession, settings: AppSettings
) -> CustomerExtrasRead:
    business = await _business(db, user)
    customer = await _customer(db, business.id, customer_id)
    of = await db.get(Customer, customer.family_of_id) if customer.family_of_id else None
    family = await db.scalars(
        select(Customer)
        .where(Customer.family_of_id == customer.id, Customer.business_id == business.id)
        .order_by(Customer.full_name)
    )
    spent = await year_spent(db, customer.id, now())
    tier, percent = tier_of(business, spent)
    prefs = await db.scalars(
        select(CustomerServicePref).where(CustomerServicePref.customer_id == customer.id)
    )
    links = await db.scalars(
        select(PayLink)
        .where(PayLink.customer_id == customer.id)
        .order_by(PayLink.created_at.desc())
        .limit(20)
    )
    return CustomerExtrasRead(
        family_of=_member(of) if of is not None else None,
        family=[_member(c) for c in family],
        tier=tier,
        tier_percent=percent,
        year_spent_minor=spent,
        prefs=[await _pref_read(db, p) for p in prefs],
        pay_links=[await _link_read(db, business, settings, link) for link in links],
    )


@router.put("/api/customers/{customer_id}/family", responses=NOT_FOUND)
async def set_family(
    customer_id: int, body: FamilyLink, user: CurrentUser, db: DbSession
) -> FamilyMember:
    """Link the customer to who looks after them (a child to a parent); null unlinks. 422
    family_loop when they'd end up in their own care."""
    customer = await _customer(db, user.business_id, customer_id)
    if body.family_of_id is not None:
        head = await _customer(db, user.business_id, body.family_of_id)
        if head.id == customer.id or head.family_of_id == customer.id:
            raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "family_loop")
    customer.family_of_id = body.family_of_id
    await db.commit()
    return _member(customer)


# Time polls


async def _poll(db: AsyncSession, business_id: int, poll_id: int) -> TimePoll:
    poll = await db.scalar(
        select(TimePoll).where(TimePoll.id == poll_id, TimePoll.business_id == business_id)
    )
    if poll is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "poll_not_found")
    return poll


def _closed(poll: TimePoll, at: datetime) -> bool:
    return poll.closed_at is not None or (poll.closes_at is not None and poll.closes_at <= at)


def _option_reads(poll: TimePoll, votes: list[PollVote], names: bool) -> list[PollOptionRead]:
    out = []
    for i, option in enumerate(poll.options):
        yes = [v for v in votes if any(p["i"] == i and not p["maybe"] for p in v.picks)]
        maybe = [v for v in votes if any(p["i"] == i and p["maybe"] for p in v.picks)]
        cap = int(str(option.get("cap", 0)))
        out.append(
            PollOptionRead(
                starts_at=datetime.fromisoformat(str(option["starts_at"])),
                minutes=int(str(option.get("minutes", 60))),
                cap=cap,
                yes=len(yes),
                maybe=len(maybe),
                names=[v.name for v in yes + maybe] if names else [],
                full=cap > 0 and len(yes) >= cap,
            )
        )
    return out


async def _poll_read(
    db: AsyncSession, business: Business, settings: AppSettings, poll: TimePoll
) -> PollRead:
    votes = list(
        await db.scalars(select(PollVote).where(PollVote.poll_id == poll.id).order_by(PollVote.id))
    )
    url = f"{settings.public_web_url.rstrip('/')}/encuesta/{poll.code}"
    return PollRead(
        id=poll.id,
        code=poll.code,
        title=poll.title,
        note=poll.note,
        options=_option_reads(poll, votes, True),
        closes_at=poll.closes_at,
        closed=_closed(poll, now()),
        chosen=poll.chosen,
        votes=len(votes),
        none_fit=sum(1 for v in votes if v.none_fit),
        created_at=poll.created_at,
        url=url,
        share_text=f"{business.name}: {poll.title}. ¿Qué horario te queda mejor? Votá acá: {url}",
        voters=[
            PollVoteRead(
                name=v.name,
                phone=v.phone,
                picks=[int(str(p["i"])) for p in v.picks if not p["maybe"]],
                maybes=[int(str(p["i"])) for p in v.picks if p["maybe"]],
                none_fit=v.none_fit,
                comment=v.comment,
                created_at=v.created_at,
            )
            for v in votes
        ],
    )


@router.get("/api/polls")
async def list_polls(user: CurrentUser, db: DbSession, settings: AppSettings) -> list[PollRead]:
    business = await _business(db, user)
    rows = await db.scalars(
        select(TimePoll)
        .where(TimePoll.business_id == business.id)
        .order_by(TimePoll.created_at.desc())
        .limit(50)
    )
    return [await _poll_read(db, business, settings, p) for p in rows]


@router.post("/api/polls", status_code=status.HTTP_201_CREATED, responses=NOT_FOUND)
async def create_poll(
    body: PollCreate, user: CurrentUser, db: DbSession, settings: AppSettings
) -> PollRead:
    business = await _business(db, user)
    if body.resource_id is not None:
        found = await db.scalar(
            select(Resource.id).where(
                Resource.id == body.resource_id, Resource.business_id == business.id
            )
        )
        if found is None:
            raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
    poll = TimePoll(
        business_id=business.id,
        code=_code(),
        title=body.title,
        note=body.note,
        options=[
            {
                "starts_at": o.starts_at.astimezone(UTC).isoformat(),
                "minutes": o.minutes,
                "cap": o.cap,
            }
            for o in sorted(body.options, key=lambda o: o.starts_at)
        ],
        closes_at=body.closes_at,
        resource_id=body.resource_id,
    )
    db.add(poll)
    await db.commit()
    return await _poll_read(db, business, settings, poll)


@router.post("/api/polls/{poll_id}/close", responses=NOT_FOUND)
async def close_poll(
    poll_id: int, body: PollClose, user: CurrentUser, db: DbSession, settings: AppSettings
) -> PollClosed:
    """Choose the time: the voters with a phone are told (simulated), and with a professional
    on the poll their time is kept in the agenda."""
    business = await _business(db, user)
    poll = await _poll(db, business.id, poll_id)
    if body.chosen >= len(poll.options):
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_option")
    at = now()
    poll.chosen = body.chosen
    poll.closed_at = at
    option = poll.options[body.chosen]
    starts = datetime.fromisoformat(str(option["starts_at"]))
    ends = starts + timedelta(minutes=int(str(option.get("minutes", 60))))
    blocked = False
    if body.block and poll.resource_id is not None:
        db.add(
            TimeOff(
                resource_id=poll.resource_id,
                starts_at=starts,
                ends_at=ends,
                reason=poll.title[:120],
            )
        )
        blocked = True
    told = 0
    if body.tell_voters:
        local = starts.astimezone(ZoneInfo(business.timezone))
        votes = await db.scalars(select(PollVote).where(PollVote.poll_id == poll.id))
        for vote in votes:
            if vote.customer_id is None:
                continue
            customer = await db.get(Customer, vote.customer_id)
            if customer is None:
                continue
            await queue(
                db,
                business,
                customer,
                _notice_kind(),
                f"Hola {vote.name.split()[0]}, {poll.title} en {business.name} queda el "
                f"{local:%d/%m} a las {local:%H:%M}. ¡Gracias por votar!",
                at,
            )
            told += 1
    await db.commit()
    return PollClosed(
        poll=await _poll_read(db, business, settings, poll), told=told, blocked=blocked
    )


def _notice_kind() -> NotificationKind:
    return NotificationKind.NOTICE


@router.delete("/api/polls/{poll_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND)
async def delete_poll(poll_id: int, user: CurrentUser, db: DbSession) -> None:
    poll = await _poll(db, user.business_id, poll_id)
    await db.delete(poll)
    await db.commit()


async def _public_poll(db: AsyncSession, code: str) -> tuple[TimePoll, Business]:
    poll = await db.scalar(select(TimePoll).where(TimePoll.code == code.upper()))
    if poll is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "poll_not_found")
    return poll, await db.get_one(Business, poll.business_id)


@router.get("/api/public/polls/{code}", responses=NOT_FOUND)
async def public_poll(code: str, db: DbSession) -> PublicPollRead:
    poll, business = await _public_poll(db, code)
    votes = list(await db.scalars(select(PollVote).where(PollVote.poll_id == poll.id)))
    return PublicPollRead(
        business_name=business.name,
        title=poll.title,
        note=poll.note,
        options=_option_reads(poll, votes, False),
        closed=_closed(poll, now()),
        chosen=poll.chosen,
        closes_at=poll.closes_at,
        timezone=business.timezone,
    )


@router.post("/api/public/polls/{code}/vote", responses=NOT_FOUND)
async def vote_poll(
    code: str, body: PollVoteIn, db: DbSession, request: Request, settings: AppSettings
) -> PublicPollRead:
    """Say which times suit you; voting again with the same phone changes your vote. 409
    poll_closed, option_full for a full time picked as a yes, 422 nothing_picked, 429
    too_many_requests."""
    from app.api.public import _guard

    _guard(request, settings, "")
    poll, business = await _public_poll(db, code)
    if _closed(poll, now()):
        raise HTTPException(status.HTTP_409_CONFLICT, "poll_closed")
    picks = {p.i: p.maybe for p in body.picks if p.i < len(poll.options)}
    if not picks and not body.none_fit:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "nothing_picked")
    customer = await customer_for(db, business, body.customer)
    vote = await db.scalar(
        select(PollVote).where(PollVote.poll_id == poll.id, PollVote.phone == customer.phone)
    )
    others = list(
        await db.scalars(
            select(PollVote).where(PollVote.poll_id == poll.id, PollVote.phone != customer.phone)
        )
    )
    for i, maybe in picks.items():
        cap = int(str(poll.options[i].get("cap", 0)))
        taken = sum(1 for v in others if any(p["i"] == i and not p["maybe"] for p in v.picks))
        if not maybe and cap > 0 and taken >= cap:
            raise HTTPException(status.HTTP_409_CONFLICT, "option_full")
    if vote is None:
        vote = PollVote(poll_id=poll.id, name=customer.full_name, phone=customer.phone)
        db.add(vote)
    vote.customer_id = customer.id
    vote.name = customer.full_name
    vote.picks = [] if body.none_fit else [{"i": i, "maybe": m} for i, m in sorted(picks.items())]
    vote.none_fit = body.none_fit
    vote.comment = body.comment
    await db.commit()
    return await public_poll(code, db)


# Stock: purchase orders, adjustments and moves


async def _product(db: AsyncSession, business_id: int, product_id: int) -> Product:
    product = await db.scalar(
        select(Product).where(Product.id == product_id, Product.business_id == business_id)
    )
    if product is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "product_not_found")
    return product


def record_move(
    db: AsyncSession,
    product: Product,
    change: int,
    reason: str,
    by: str = "",
    note: str = "",
) -> None:
    """Note a change to the product's stock (the caller changes the stock itself)."""
    if change == 0:
        return
    db.add(
        StockMove(
            business_id=product.business_id,
            product_id=product.id,
            change=change,
            reason=reason,
            note=note[:200],
            cost_minor=product.cost_minor * abs(change),
            by=by[:120],
        )
    )


def _order_message(business: Business, order: PurchaseOrder, names: dict[int, str]) -> str:
    lines = "\n".join(
        f"- {line['quantity']} x {names.get(int(str(line['product_id'])), '?')}"
        for line in order.lines
    )
    hello = f"Hola {order.supplier}, " if order.supplier else "Hola, "
    note = f"\n{order.note}" if order.note else ""
    return f"{hello}te pido para {business.name}:\n{lines}{note}\nGracias."


async def _order_read(
    db: AsyncSession, business: Business, order: PurchaseOrder
) -> PurchaseOrderRead:
    ids = [int(str(line["product_id"])) for line in order.lines]
    products = {p.id: p for p in await db.scalars(select(Product).where(Product.id.in_(ids)))}
    names = {i: p.name for i, p in products.items()}
    lines = []
    total = 0
    for line in order.lines:
        pid = int(str(line["product_id"]))
        cost = line.get("cost_minor")
        unit = (
            int(str(cost))
            if cost is not None
            else (products[pid].cost_minor if pid in products else 0)
        )
        total += unit * int(str(line["quantity"]))
        lines.append(
            OrderLineRead(
                product_id=pid,
                product_name=names.get(pid, ""),
                quantity=int(str(line["quantity"])),
                cost_minor=int(str(cost)) if cost is not None else None,
            )
        )
    late = (
        order.received_at is None
        and order.sent_at is not None
        and order.sent_at <= now() - timedelta(days=7)
    )
    return PurchaseOrderRead(
        id=order.id,
        supplier=order.supplier,
        supplier_phone=order.supplier_phone,
        note=order.note,
        lines=lines,
        total_minor=total,
        sent_at=order.sent_at,
        received_at=order.received_at,
        created_at=order.created_at,
        message=_order_message(business, order, names),
        late=late,
    )


async def _order(db: AsyncSession, business_id: int, order_id: int) -> PurchaseOrder:
    order = await db.scalar(
        select(PurchaseOrder).where(
            PurchaseOrder.id == order_id, PurchaseOrder.business_id == business_id
        )
    )
    if order is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "order_not_found")
    return order


@router.get("/api/purchase-orders")
async def list_orders(user: CurrentUser, db: DbSession) -> list[PurchaseOrderRead]:
    business = await _business(db, user)
    rows = await db.scalars(
        select(PurchaseOrder)
        .where(PurchaseOrder.business_id == business.id)
        .order_by(PurchaseOrder.received_at.is_not(None), PurchaseOrder.created_at.desc())
        .limit(100)
    )
    return [await _order_read(db, business, o) for o in rows]


@router.post("/api/purchase-orders", status_code=status.HTTP_201_CREATED, responses=NOT_FOUND)
async def create_order(
    body: PurchaseOrderIn, user: CurrentUser, db: DbSession
) -> PurchaseOrderRead:
    business = await _business(db, user)
    for line in body.lines:
        await _product(db, business.id, line.product_id)
    order = PurchaseOrder(
        business_id=business.id,
        supplier=body.supplier,
        supplier_phone=body.supplier_phone,
        note=body.note,
        lines=[line.model_dump() for line in body.lines],
    )
    db.add(order)
    await db.commit()
    return await _order_read(db, business, order)


@router.post("/api/purchase-orders/from-shopping-list", status_code=status.HTTP_201_CREATED)
async def orders_from_shopping_list(user: CurrentUser, db: DbSession) -> list[PurchaseOrderRead]:
    """One order per supplier with every product at or under its warning level, enough to get
    back to twice that level."""
    business = await _business(db, user)
    low = await db.scalars(
        select(Product).where(
            Product.business_id == business.id,
            Product.is_active,
            Product.stock.is_not(None),
            Product.low_stock_at > 0,
            Product.stock <= Product.low_stock_at,
        )
    )
    by_supplier: dict[tuple[str, str], list[Product]] = defaultdict(list)
    for product in low:
        by_supplier[(product.supplier, product.supplier_phone)].append(product)
    made = []
    for (supplier, phone), products in sorted(by_supplier.items()):
        order = PurchaseOrder(
            business_id=business.id,
            supplier=supplier,
            supplier_phone=phone,
            lines=[
                {
                    "product_id": p.id,
                    "quantity": max(1, p.low_stock_at * 2 - (p.stock or 0)),
                    "cost_minor": None,
                }
                for p in products
            ],
        )
        db.add(order)
        made.append(order)
    await db.commit()
    return [await _order_read(db, business, o) for o in made]


@router.post("/api/purchase-orders/{order_id}/send", responses=NOT_FOUND)
async def send_order(order_id: int, user: CurrentUser, db: DbSession) -> PurchaseOrderRead:
    """Mark it sent; the message goes to the supplier's phone (simulated)."""
    business = await _business(db, user)
    order = await _order(db, business.id, order_id)
    read = await _order_read(db, business, order)
    order.sent_at = order.sent_at or now()
    await staff_message(db, business, "purchase_order", order.supplier_phone, read.message)
    await db.commit()
    return await _order_read(db, business, order)


@router.post("/api/purchase-orders/{order_id}/receive", responses=NOT_FOUND)
async def receive_order(order_id: int, user: CurrentUser, db: DbSession) -> PurchaseOrderRead:
    """It arrived: each line adds to its product's stock, and a cost on the line becomes the
    product's cost. 409 already_received."""
    business = await _business(db, user)
    order = await _order(db, business.id, order_id)
    if order.received_at is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "already_received")
    for line in order.lines:
        product = await db.get(Product, int(str(line["product_id"])))
        if product is None:
            continue
        if line.get("cost_minor") is not None:
            product.cost_minor = int(str(line["cost_minor"]))
        quantity = int(str(line["quantity"]))
        if product.stock is not None:
            product.stock += quantity
        record_move(db, product, quantity, "purchase", user.full_name or user.email, order.supplier)
    order.received_at = now()
    order.sent_at = order.sent_at or order.received_at
    await db.commit()
    return await _order_read(db, business, order)


@router.delete(
    "/api/purchase-orders/{order_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND
)
async def delete_order(order_id: int, user: CurrentUser, db: DbSession) -> None:
    order = await _order(db, user.business_id, order_id)
    await db.delete(order)
    await db.commit()


@router.post("/api/products/{product_id}/adjust", responses=NOT_FOUND)
async def adjust_stock(
    product_id: int, body: StockAdjust, user: CurrentUser, db: DbSession
) -> StockMoveRead:
    """Change the stock with a reason, or set what was counted (the difference is recorded).
    409 not_counted for a product without stock; 422 no_change."""
    product = await _product(db, user.business_id, product_id)
    if product.stock is None:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_counted")
    if body.counted is not None:
        change = body.counted - product.stock
        reason = "count"
    elif body.change:
        change = body.change
        reason = body.reason
    else:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "no_change")
    if change == 0:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "no_change")
    product.stock = max(0, product.stock + change)
    record_move(db, product, change, reason, user.full_name or user.email, body.note)
    await db.commit()
    move = await db.scalar(
        select(StockMove).where(StockMove.product_id == product.id).order_by(StockMove.id.desc())
    )
    assert move is not None
    return _move_read(move, product.name)


def _move_read(move: StockMove, name: str) -> StockMoveRead:
    return StockMoveRead(
        id=move.id,
        product_id=move.product_id,
        product_name=name,
        change=move.change,
        reason=move.reason,
        note=move.note,
        cost_minor=move.cost_minor,
        by=move.by,
        created_at=move.created_at,
    )


@router.get("/api/products/{product_id}/moves", responses=NOT_FOUND)
async def product_moves(product_id: int, user: CurrentUser, db: DbSession) -> list[StockMoveRead]:
    product = await _product(db, user.business_id, product_id)
    rows = await db.scalars(
        select(StockMove)
        .where(StockMove.product_id == product.id)
        .order_by(StockMove.created_at.desc(), StockMove.id.desc())
        .limit(200)
    )
    return [_move_read(m, product.name) for m in rows]


@router.get("/api/reports/stock")
async def stock_report(user: CurrentUser, db: DbSession) -> StockReportRead:
    """What the stock is worth at cost and at its price, this month's losses at cost, products
    that didn't move in 60 days and orders sent a week ago or more that didn't arrive."""
    business = await _business(db, user)
    at = now()
    products = list(
        await db.scalars(
            select(Product).where(
                Product.business_id == business.id, Product.is_active, Product.stock.is_not(None)
            )
        )
    )
    tz = ZoneInfo(business.timezone)
    today = local_day(business, at)
    month_start = day_bounds(today.replace(day=1), tz)[0]
    losses = list(
        await db.scalars(
            select(StockMove)
            .where(
                StockMove.business_id == business.id,
                StockMove.reason.in_(("loss", "breakage")),
                StockMove.created_at >= month_start,
            )
            .order_by(StockMove.created_at.desc())
        )
    )
    names = {p.id: p.name for p in products}
    moved = set(
        await db.scalars(
            select(StockMove.product_id).where(
                StockMove.business_id == business.id,
                StockMove.created_at >= at - timedelta(days=60),
            )
        )
    )
    late = (
        await db.scalar(
            select(func.count(PurchaseOrder.id)).where(
                PurchaseOrder.business_id == business.id,
                PurchaseOrder.received_at.is_(None),
                PurchaseOrder.sent_at <= at - timedelta(days=7),
            )
        )
        or 0
    )
    return StockReportRead(
        currency=business.currency,
        units=sum(p.stock or 0 for p in products),
        value_cost_minor=sum((p.stock or 0) * p.cost_minor for p in products),
        value_sale_minor=sum((p.stock or 0) * p.price_minor for p in products),
        losses_minor=sum(m.cost_minor for m in losses),
        losses=[_move_read(m, names.get(m.product_id, "")) for m in losses[:50]],
        idle=sorted(
            p.name
            for p in products
            if p.id not in moved and (p.stock or 0) > 0 and p.created_at <= at - timedelta(days=60)
        ),
        late_orders=late,
    )


@router.get("/api/products/export.csv")
async def export_products(user: CurrentUser, db: DbSession) -> Response:
    rows = await db.scalars(
        select(Product).where(Product.business_id == user.business_id).order_by(Product.name)
    )
    return csv_response(
        "productos.csv",
        [
            "nombre",
            "codigo",
            "categoria",
            "precio",
            "costo",
            "stock",
            "aviso",
            "proveedor",
            "telefono_proveedor",
            "activo",
        ],
        (
            [
                p.name,
                p.code,
                p.category,
                p.price_minor / 100,
                p.cost_minor / 100,
                "" if p.stock is None else p.stock,
                p.low_stock_at,
                p.supplier,
                p.supplier_phone,
                "si" if p.is_active else "no",
            ]
            for p in rows
        ),
    )


@router.get("/api/stock-moves/export.csv")
async def export_moves(user: CurrentUser, db: DbSession) -> Response:
    rows = await db.execute(
        select(StockMove, Product.name)
        .join(Product, Product.id == StockMove.product_id)
        .where(StockMove.business_id == user.business_id)
        .order_by(StockMove.created_at.desc())
        .limit(5000)
    )
    return csv_response(
        "movimientos-de-stock.csv",
        ["fecha", "producto", "cambio", "motivo", "nota", "costo", "quien"],
        (
            [
                m.created_at.date().isoformat(),
                name,
                m.change,
                REASONS.get(m.reason, m.reason),
                m.note,
                m.cost_minor / 100,
                m.by,
            ]
            for m, name in rows
        ),
    )


def _money(text: str) -> int | None:
    cleaned = text.strip().replace("$", "").replace(" ", "")
    if not cleaned:
        return None
    if "," in cleaned:
        cleaned = cleaned.replace(".", "").replace(",", ".")
    try:
        return round(float(cleaned) * 100)
    except ValueError:
        return None


@router.post("/api/products/import")
async def import_products(body: ProductImport, user: OwnerUser, db: DbSession) -> ProductImportRead:
    """A CSV with nombre, precio and optionally codigo, categoria, costo, stock, proveedor:
    products with the same name (or code) are updated, the rest added. Up to 1000 rows."""
    raw = body.csv.lstrip("\ufeff")
    sample = raw[:2000]
    delimiter = ";" if sample.count(";") > sample.count(",") else ","
    reader = csv.DictReader(io.StringIO(raw), delimiter=delimiter)
    existing = list(
        await db.scalars(select(Product).where(Product.business_id == user.business_id))
    )
    by_name = {p.name.strip().lower(): p for p in existing}
    by_code = {p.code.strip().lower(): p for p in existing if p.code}
    created = updated = 0
    skipped: list[str] = []
    for n, row in enumerate(reader, start=2):
        if n > 1001:
            skipped.append(f"{n}: más de 1000 filas")
            break
        clean = {(k or "").strip().lower(): (v or "").strip() for k, v in row.items()}
        name = clean.get("nombre", "")[:80]
        price = _money(clean.get("precio", ""))
        if not name or price is None:
            skipped.append(f"{n}: falta el nombre o el precio")
            continue
        code = clean.get("codigo", "")[:40]
        product = by_code.get(code.lower()) if code else None
        product = product or by_name.get(name.lower())
        if product is None:
            product = Product(business_id=user.business_id, name=name, price_minor=price)
            db.add(product)
            by_name[name.lower()] = product
            created += 1
        else:
            updated += 1
        product.price_minor = price
        if code:
            product.code = code
        if clean.get("categoria"):
            product.category = clean["categoria"][:40]
        cost = _money(clean.get("costo", ""))
        if cost is not None:
            product.cost_minor = cost
        if clean.get("stock", "").lstrip("-").isdigit():
            product.stock = max(0, int(clean["stock"]))
        if clean.get("proveedor"):
            product.supplier = clean["proveedor"][:80]
    await db.commit()
    return ProductImportRead(created=created, updated=updated, skipped=skipped[:50])


@router.get("/api/gift-cards/export.csv")
async def export_gift_cards(user: CurrentUser, db: DbSession) -> Response:
    rows = await db.scalars(
        select(GiftCard)
        .where(GiftCard.business_id == user.business_id)
        .order_by(GiftCard.created_at.desc())
    )
    return csv_response(
        "gift-cards.csv",
        ["codigo", "para", "monto", "saldo", "vence", "online", "activa", "creada"],
        (
            [
                g.code,
                g.recipient,
                g.amount_minor / 100,
                g.balance_minor / 100,
                g.expires_at.isoformat() if g.expires_at else "",
                "si" if g.online else "no",
                "si" if g.is_active else "no",
                g.created_at.date().isoformat(),
            ]
            for g in rows
        ),
    )


# More reports


@router.get("/api/reports/more")
async def more_reports(
    user: OwnerUser,
    db: DbSession,
    from_: Annotated[date, Query(alias="from")],
    to: Annotated[date, Query()],
) -> MoreReportsRead:
    """Gift card balances, how many new customers came back, money by weekday, the average
    ticket of new and returning customers, the team's ranking, customers missing data, why
    bookings were cancelled, what each campaign brought and the NPS, between two local dates."""
    if to < from_ or (to - from_).days > 366:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "invalid_range")
    business = await _business(db, user)
    at = now()
    tz = ZoneInfo(business.timezone)
    start = day_bounds(from_, tz)[0]
    end = day_bounds(to, tz)[1]
    cards = list(
        await db.scalars(
            select(GiftCard).where(
                GiftCard.business_id == business.id,
                GiftCard.is_active,
                GiftCard.balance_minor > 0,
                or_(GiftCard.expires_at.is_(None), GiftCard.expires_at >= local_day(business, at)),
            )
        )
    )
    soon = sorted(
        (
            c
            for c in cards
            if c.expires_at is not None
            and c.expires_at <= local_day(business, at) + timedelta(days=30)
        ),
        key=lambda c: c.expires_at or date.max,
    )
    bookings = list(
        await db.scalars(
            select(Booking).where(
                Booking.business_id == business.id,
                Booking.starts_at >= start,
                Booking.starts_at < end,
            )
        )
    )
    came = [b for b in bookings if b.status == BookingStatus.COMPLETED]
    by_day = [RevenueByDay(weekday=d, bookings=0, revenue_minor=0) for d in range(7)]
    for b in came:
        day = by_day[b.starts_at.astimezone(tz).weekday()]
        day.bookings += 1
        day.revenue_minor += b.price_minor
    # Each customer's first completed visit ever: new in the period when it falls in it.
    firsts = dict(
        (
            await db.execute(
                select(Booking.customer_id, func.min(Booking.starts_at))
                .where(
                    Booking.business_id == business.id, Booking.status == BookingStatus.COMPLETED
                )
                .group_by(Booking.customer_id)
            )
        ).all()
    )
    new_tickets = [b.price_minor for b in came if firsts.get(b.customer_id) == b.starts_at]
    old_tickets = [b.price_minor for b in came if firsts.get(b.customer_id) != b.starts_at]
    # Retention: customers whose first visit was in each of the last 6 months, and how many came
    # again within 90 days of it.
    visits: dict[int, list[datetime]] = defaultdict(list)
    for customer_id, starts_at in (
        await db.execute(
            select(Booking.customer_id, Booking.starts_at).where(
                Booking.business_id == business.id,
                Booking.status == BookingStatus.COMPLETED,
                Booking.starts_at >= at - timedelta(days=400),
            )
        )
    ).all():
        visits[customer_id].append(starts_at)
    today = local_day(business, at)
    retention = []
    for back in range(5, -1, -1):
        year = today.year + (today.month - 1 - back) // 12
        month = (today.month - 1 - back) % 12 + 1
        label = f"{year}-{month:02d}"
        news = [c for c, first in firsts.items() if first.astimezone(tz).strftime("%Y-%m") == label]
        again = sum(
            1
            for c in news
            if any(firsts[c] < v <= firsts[c] + timedelta(days=90) for v in visits.get(c, []))
        )
        retention.append(RetentionMonth(month=label, new=len(news), back=again))
    # The team: money, bookings, average rating and how many of their customers booked them again.
    resources = list(
        await db.scalars(
            select(Resource).where(Resource.business_id == business.id, Resource.is_active)
        )
    )
    ratings: dict[int, list[int]] = defaultdict(list)
    for resource_id, rating in (
        await db.execute(
            select(Booking.resource_id, Review.rating)
            .join(Review, Review.booking_id == Booking.id)
            .where(
                Booking.business_id == business.id,
                Review.created_at >= start,
                Review.created_at < end,
            )
        )
    ).all():
        ratings[resource_id].append(rating)
    later = list(
        (
            await db.execute(
                select(Booking.customer_id, Booking.resource_id, Booking.starts_at).where(
                    Booking.business_id == business.id,
                    Booking.starts_at >= start,
                    Booking.status.in_(
                        (
                            BookingStatus.COMPLETED,
                            BookingStatus.CONFIRMED,
                            BookingStatus.PENDING_DEPOSIT,
                        )
                    ),
                )
            )
        ).all()
    )
    team = []
    for r in resources:
        mine = [b for b in came if b.resource_id == r.id]
        customers = {b.customer_id: b.starts_at for b in sorted(mine, key=lambda b: b.starts_at)}
        rebooked = sum(
            1
            for c, first in customers.items()
            if any(lc == c and lr == r.id and ls > first for lc, lr, ls in later)
        )
        rated = ratings.get(r.id, [])
        team.append(
            TeamRank(
                resource_id=r.id,
                name=r.name,
                revenue_minor=sum(b.price_minor for b in mine),
                bookings=len(mine),
                rating=round(sum(rated) / len(rated), 2) if rated else None,
                rebook_percent=round(rebooked * 100 / len(customers)) if customers else None,
            )
        )
    team.sort(key=lambda t: (-t.revenue_minor, -t.bookings, t.name))
    reasons = Counter(
        (b.cancel_reason or "Sin motivo").strip()
        for b in bookings
        if b.status == BookingStatus.CANCELLED
    )
    campaigns = list(
        await db.scalars(
            select(Campaign)
            .where(
                Campaign.business_id == business.id,
                Campaign.created_at >= start,
                Campaign.created_at < end,
                Campaign.cancelled_at.is_(None),
            )
            .order_by(Campaign.created_at.desc())
            .limit(20)
        )
    )
    results = []
    for c in campaigns:
        sent = c.send_at or c.created_at
        booked = 0
        if c.customer_ids:
            booked = int(
                await db.scalar(
                    select(func.count(func.distinct(Booking.customer_id))).where(
                        Booking.customer_id.in_(c.customer_ids),
                        Booking.created_at >= sent,
                        Booking.created_at < sent + timedelta(days=14),
                    )
                )
                or 0
            )
        results.append(
            CampaignResult(
                id=c.id, body=c.body[:120], sent_at=sent, recipients=c.recipients, booked=booked
            )
        )
    scores = list(
        await db.scalars(
            select(Review.nps).where(
                Review.business_id == business.id,
                Review.nps.is_not(None),
                Review.created_at >= start,
                Review.created_at < end,
            )
        )
    )
    answered = [s for s in scores if s is not None]
    promoters = sum(1 for s in answered if s >= 9)
    detractors = sum(1 for s in answered if s <= 6)
    return MoreReportsRead(
        currency=business.currency,
        gift_card_balance_minor=sum(c.balance_minor for c in cards),
        gift_cards_open=len(cards),
        gift_cards_expiring=[
            GiftCardSoon(
                code=c.code,
                recipient=c.recipient,
                balance_minor=c.balance_minor,
                expires_at=c.expires_at,
            )
            for c in soon[:20]
            if c.expires_at is not None
        ],
        retention=retention,
        by_weekday=by_day,
        ticket_new_minor=sum(new_tickets) // len(new_tickets) if new_tickets else None,
        ticket_returning_minor=sum(old_tickets) // len(old_tickets) if old_tickets else None,
        team=team,
        incomplete_customers=len(await _incomplete(db, business.id, 10000)),
        cancel_reasons=[ReasonTotal(reason=r, count=n) for r, n in reasons.most_common(10)],
        campaigns=results,
        nps=NpsRead(
            answers=len(answered),
            promoters=promoters,
            passives=len(answered) - promoters - detractors,
            detractors=detractors,
            score=round((promoters - detractors) * 100 / len(answered)) if answered else None,
        ),
    )


async def _incomplete(db: AsyncSession, business_id: int, limit: int) -> list[IncompleteCustomer]:
    rows = await db.scalars(
        select(Customer)
        .where(Customer.business_id == business_id, Customer.archived.is_(False))
        .order_by(Customer.full_name)
    )
    out = []
    for c in rows:
        missing = []
        if not c.email:
            missing.append("email")
        if len(re.sub(r"\D", "", c.phone)) < 10:
            missing.append("phone")
        if len(c.full_name.split()) < 2:
            missing.append("last_name")
        if missing:
            out.append(
                IncompleteCustomer(id=c.id, full_name=c.full_name, phone=c.phone, missing=missing)
            )
            if len(out) >= limit:
                break
    return out


@router.get("/api/customers/incomplete")
async def incomplete_customers(user: CurrentUser, db: DbSession) -> list[IncompleteCustomer]:
    """Customers missing an email, a full phone number or a last name, 200 at most."""
    return await _incomplete(db, user.business_id, 200)


# Saved segments and templates


async def _audience(db: AsyncSession, business: Business, tag: str, inactive_days: int) -> int:
    from app.api.campaigns import audience_for

    return len(await audience_for(db, business, tag or None, inactive_days or None))


@router.get("/api/segments")
async def list_segments(user: CurrentUser, db: DbSession) -> list[SegmentRead]:
    business = await _business(db, user)
    rows = await db.scalars(
        select(SavedSegment)
        .where(SavedSegment.business_id == business.id)
        .order_by(SavedSegment.name)
    )
    out = []
    for s in rows:
        read = SegmentRead.model_validate(s)
        read.recipients = await _audience(db, business, s.tag, s.inactive_days)
        out.append(read)
    return out


@router.post("/api/segments", status_code=status.HTTP_201_CREATED)
async def create_segment(body: SegmentIn, user: CurrentUser, db: DbSession) -> SegmentRead:
    business = await _business(db, user)
    segment = SavedSegment(
        business_id=business.id,
        name=body.name,
        tag=body.tag or "",
        inactive_days=body.inactive_days or 0,
    )
    db.add(segment)
    await db.commit()
    read = SegmentRead.model_validate(segment)
    read.recipients = await _audience(db, business, segment.tag, segment.inactive_days)
    return read


@router.delete(
    "/api/segments/{segment_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND
)
async def delete_segment(segment_id: int, user: CurrentUser, db: DbSession) -> None:
    segment = await db.scalar(
        select(SavedSegment).where(
            SavedSegment.id == segment_id, SavedSegment.business_id == user.business_id
        )
    )
    if segment is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "segment_not_found")
    await db.delete(segment)
    await db.commit()


@router.get("/api/campaign-templates")
async def list_templates(user: CurrentUser, db: DbSession) -> list[TemplateRead]:
    rows = await db.scalars(
        select(CampaignTemplate)
        .where(CampaignTemplate.business_id == user.business_id)
        .order_by(CampaignTemplate.name)
    )
    return [TemplateRead.model_validate(t) for t in rows]


@router.post("/api/campaign-templates", status_code=status.HTTP_201_CREATED)
async def create_template(body: TemplateIn, user: CurrentUser, db: DbSession) -> TemplateRead:
    template = CampaignTemplate(business_id=user.business_id, name=body.name, body=body.body)
    db.add(template)
    await db.commit()
    return TemplateRead.model_validate(template)


@router.delete(
    "/api/campaign-templates/{template_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    responses=NOT_FOUND,
)
async def delete_template(template_id: int, user: CurrentUser, db: DbSession) -> None:
    template = await db.scalar(
        select(CampaignTemplate).where(
            CampaignTemplate.id == template_id, CampaignTemplate.business_id == user.business_id
        )
    )
    if template is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "template_not_found")
    await db.delete(template)
    await db.commit()


@router.post("/api/campaigns/{campaign_id}/cancel", responses=NOT_FOUND)
async def cancel_campaign(campaign_id: int, user: CurrentUser, db: DbSession) -> dict[str, int]:
    """Stop a scheduled campaign: its messages that didn't go out yet are cancelled. 409
    already_sent when every message went."""
    campaign = await db.scalar(
        select(Campaign).where(Campaign.id == campaign_id, Campaign.business_id == user.business_id)
    )
    if campaign is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "campaign_not_found")
    at = now()
    pending = list(
        await db.scalars(
            select(Notification).where(
                Notification.id.in_(campaign.notification_ids or [0]),
                Notification.send_at > at,
                Notification.cancelled.is_(False),
            )
        )
    )
    if not pending:
        raise HTTPException(status.HTTP_409_CONFLICT, "already_sent")
    for n in pending:
        n.cancelled = True
    campaign.cancelled_at = at
    await db.commit()
    return {"cancelled": len(pending)}


async def win_back(db: AsyncSession, business: Business, at: datetime) -> int:
    """Customers whose last visit was `winback_days` ago or more and have nothing booked get a
    one-use coupon by message (simulated), once per absence. Run when the outbox is read."""
    from app.models import Coupon, CouponKind, NotificationKind

    if business.winback_days <= 0 or business.winback_percent <= 0:
        return 0
    last = (
        select(Booking.customer_id, func.max(Booking.starts_at).label("last"))
        .where(Booking.business_id == business.id, Booking.status == BookingStatus.COMPLETED)
        .group_by(Booking.customer_id)
        .subquery()
    )
    upcoming = select(Booking.customer_id).where(
        Booking.business_id == business.id, Booking.starts_at > at, holds_time(at)
    )
    rows = await db.execute(
        select(Customer, last.c.last)
        .join(last, last.c.customer_id == Customer.id)
        .where(
            Customer.business_id == business.id,
            Customer.accepts_marketing,
            Customer.blocked.is_(False),
            last.c.last <= at - timedelta(days=business.winback_days),
            last.c.last >= at - timedelta(days=business.winback_days + 60),
            or_(Customer.winback_at.is_(None), Customer.winback_at < last.c.last),
            Customer.id.not_in(upcoming),
        )
        .limit(50)
    )
    sent = 0
    for customer, _last in rows.all():
        code = "VOLVE" + "".join(secrets.choice(CODE_LETTERS) for _ in range(5))
        db.add(
            Coupon(
                business_id=business.id,
                code=code,
                kind=CouponKind.PERCENT,
                value=business.winback_percent,
                max_uses=1,
                valid_until=(at + timedelta(days=30)).date(),
            )
        )
        await queue(
            db,
            business,
            customer,
            NotificationKind.CAMPAIGN,
            f"Hola {customer.full_name.split()[0]}, te extrañamos en {business.name}. "
            f"Volvé con {business.winback_percent}% de descuento usando el código {code} "
            "en los próximos 30 días.",
            at,
        )
        customer.winback_at = at
        sent += 1
    return sent


# Payment links


async def _link_read(
    db: AsyncSession, business: Business, settings: AppSettings, link: PayLink
) -> PayLinkRead:
    customer = await db.get(Customer, link.customer_id) if link.customer_id else None
    at = now()
    state = (
        "paid"
        if link.paid_at
        else "expired"
        if link.expires_at is not None and link.expires_at <= at
        else "open"
    )
    url = f"{settings.public_web_url.rstrip('/')}/cobro/{link.code}"
    return PayLinkRead(
        id=link.id,
        code=link.code,
        concept=link.concept,
        amount_minor=link.amount_minor,
        currency=business.currency,
        customer_id=link.customer_id,
        customer_name=customer.full_name if customer else "",
        expires_at=link.expires_at,
        paid_at=link.paid_at,
        paid_by=link.paid_by,
        status=state,
        url=url,
        share_text=f"{business.name}: {link.concept}, "
        f"{amount(link.amount_minor, business.currency)}. Podés pagarlo acá: {url}",
        created_at=link.created_at,
    )


@router.get("/api/pay-links")
async def list_pay_links(
    user: CurrentUser, db: DbSession, settings: AppSettings
) -> list[PayLinkRead]:
    business = await _business(db, user)
    rows = await db.scalars(
        select(PayLink)
        .where(PayLink.business_id == business.id)
        .order_by(PayLink.created_at.desc())
        .limit(100)
    )
    return [await _link_read(db, business, settings, link) for link in rows]


@router.post("/api/pay-links", status_code=status.HTTP_201_CREATED, responses=NOT_FOUND)
async def create_pay_link(
    body: PayLinkIn, user: CurrentUser, db: DbSession, settings: AppSettings
) -> PayLinkRead:
    business = await _business(db, user)
    if body.customer_id is not None:
        await _customer(db, business.id, body.customer_id)
    expires = (
        day_bounds(body.expires_on, ZoneInfo(business.timezone))[1] if body.expires_on else None
    )
    link = PayLink(
        business_id=business.id,
        code=_code(),
        concept=body.concept,
        amount_minor=body.amount_minor,
        customer_id=body.customer_id,
        expires_at=expires,
    )
    db.add(link)
    await db.commit()
    return await _link_read(db, business, settings, link)


@router.delete(
    "/api/pay-links/{link_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND
)
async def delete_pay_link(link_id: int, user: CurrentUser, db: DbSession) -> None:
    """Remove a link nobody paid. 409 already_paid."""
    link = await db.scalar(
        select(PayLink).where(PayLink.id == link_id, PayLink.business_id == user.business_id)
    )
    if link is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "link_not_found")
    if link.paid_at is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "already_paid")
    await db.delete(link)
    await db.commit()


async def _public_link(db: AsyncSession, code: str) -> tuple[PayLink, Business]:
    link = await db.scalar(select(PayLink).where(PayLink.code == code.upper()))
    if link is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "link_not_found")
    return link, await db.get_one(Business, link.business_id)


def _public_link_read(link: PayLink, business: Business) -> PublicPayLinkRead:
    at = now()
    return PublicPayLinkRead(
        business_name=business.name,
        concept=link.concept,
        amount_minor=link.amount_minor,
        currency=business.currency,
        status="paid"
        if link.paid_at
        else "expired"
        if link.expires_at is not None and link.expires_at <= at
        else "open",
        paid_at=link.paid_at,
    )


@router.get("/api/public/pay-links/{code}", responses=NOT_FOUND)
async def public_pay_link(code: str, db: DbSession) -> PublicPayLinkRead:
    link, business = await _public_link(db, code)
    return _public_link_read(link, business)


@router.post("/api/public/pay-links/{code}/pay", responses=NOT_FOUND)
async def pay_pay_link(
    code: str, body: PayLinkPay, db: DbSession, request: Request, settings: AppSettings
) -> PublicPayLinkRead:
    """Pay it (simulated): it counts as other income of the business. 409 already_paid or
    link_expired, 429 too_many_requests."""
    from app.api.public import _guard

    _guard(request, settings, "")
    link, business = await _public_link(db, code)
    at = now()
    if link.paid_at is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "already_paid")
    if link.expires_at is not None and link.expires_at <= at:
        raise HTTPException(status.HTTP_409_CONFLICT, "link_expired")
    link.paid_at = at
    link.paid_by = body.full_name
    db.add(
        OtherIncome(
            business_id=business.id,
            customer_id=link.customer_id,
            kind="pay_link",
            amount_minor=link.amount_minor,
            method=CounterMethod.OTHER,
            note=f"Link de cobro: {link.concept}"[:200],
        )
    )
    await db.commit()
    return _public_link_read(link, business)


# Bookings: partial refund, pencilled bookings, restoring and history


async def _booking(db: AsyncSession, business_id: int, booking_id: int) -> Booking:
    booking = await db.scalar(
        select(Booking).where(Booking.id == booking_id, Booking.business_id == business_id)
    )
    if booking is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "booking_not_found")
    return booking


async def _read(db: AsyncSession, business_id: int, booking_id: int) -> BookingRead:
    from app.api.bookings import _read as read_booking

    return await read_booking(db, business_id, booking_id)


@router.post("/api/bookings/{booking_id}/refund-part", responses=NOT_FOUND)
async def refund_part(
    booking_id: int, body: PartialRefund, user: OwnerUser, db: DbSession
) -> BookingRead:
    """Give back part of the deposit paid (simulated). 422 too_much when it's more than what
    was paid and not given back yet."""
    booking = await _booking(db, user.business_id, booking_id)
    paid = booking.deposit_minor if booking.deposit_paid else 0
    if body.amount_minor > paid - booking.refunded_minor:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "too_much")
    booking.refunded_minor += body.amount_minor
    booking.refund_due = False
    await db.commit()
    return await _read(db, user.business_id, booking.id)


@router.post("/api/bookings/{booking_id}/confirm-pencil", responses=NOT_FOUND)
async def confirm_pencil(booking_id: int, user: CurrentUser, db: DbSession) -> BookingRead:
    """A pencilled booking is now firm. 409 not_pencilled."""
    booking = await _booking(db, user.business_id, booking_id)
    if booking.tentative_until is None:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_pencilled")
    booking.tentative_until = None
    await db.commit()
    return await _read(db, user.business_id, booking.id)


@router.post("/api/bookings/{booking_id}/restore", responses=NOT_FOUND)
async def restore_booking(
    booking_id: int, user: CurrentUser, db: DbSession, settings: AppSettings
) -> BookingRead:
    """Bring back a cancelled booking that hasn't started, while its time is still free. 409
    not_cancelled, already_started or slot_taken."""
    from app.activity import log
    from app.bookings import save_booking
    from app.models import ActivityAction
    from app.notify import booking_changed

    booking = await _booking(db, user.business_id, booking_id)
    at = now()
    await expire_holds(db, at)
    if booking.status != BookingStatus.CANCELLED:
        raise HTTPException(status.HTTP_409_CONFLICT, "not_cancelled")
    if booking.starts_at <= at:
        raise HTTPException(status.HTTP_409_CONFLICT, "already_started")
    clash = await db.scalar(
        select(Booking.id).where(
            Booking.resource_id == booking.resource_id,
            Booking.id != booking.id,
            Booking.starts_at < booking.blocked_until,
            Booking.blocked_until > booking.starts_at,
            Booking.overbooked.is_(False),
            holds_time(at),
        )
    )
    if clash is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "slot_taken")
    booking.status = BookingStatus.CONFIRMED
    booking.cancelled_at = None
    booking.cancel_reason = ""
    booking.cancelled_by = None
    await save_booking(db)
    await booking_changed(db, settings, booking, BookingStatus.CANCELLED, at)
    await log(db, user, ActivityAction.STATUS_CHANGED, at, booking, status="confirmed")
    await db.commit()
    return await _read(db, user.business_id, booking.id)


ACTION_WORDS = {
    "booking_created": "Turno creado",
    "series_created": "Turno fijo creado",
    "series_cancelled": "Turno fijo cancelado",
    "status_changed": "Cambio de estado",
    "booking_moved": "Cambio de horario",
    "staff_note": "Nota interna",
    "payment_taken": "Cobro",
    "payment_undone": "Cobro anulado",
}
STATUS_WORDS = {
    "confirmed": "confirmado",
    "cancelled": "cancelado",
    "completed": "atendido",
    "no_show": "no vino",
    "pending_approval": "por aprobar",
    "pending_deposit": "esperando la seña",
    "expired": "vencido",
}


@router.get("/api/bookings/{booking_id}/history", responses=NOT_FOUND)
async def booking_history(booking_id: int, user: CurrentUser, db: DbSession) -> list[HistoryEntry]:
    """Everything that happened to the booking: who did what in the panel and each message,
    oldest first."""
    business = await _business(db, user)
    booking = await _booking(db, business.id, booking_id)
    tz = ZoneInfo(business.timezone)
    out = [
        HistoryEntry(
            at=booking.created_at,
            what="Reservado online" if booking.source == "online" else "Cargado en el panel",
            who=booking.created_by_name or "",
        )
    ]
    rows = await db.execute(
        select(ActivityEntry, User.full_name)
        .outerjoin(User, User.id == ActivityEntry.user_id)
        .where(ActivityEntry.booking_id == booking.id)
        .order_by(ActivityEntry.created_at)
    )
    for entry, who in rows.all():
        if entry.action == "booking_created":
            continue
        what = ACTION_WORDS.get(entry.action, entry.action)
        if entry.status:
            what += f": {STATUS_WORDS.get(entry.status, entry.status)}"
        if entry.moved_to is not None:
            what += f" al {entry.moved_to.astimezone(tz):%d/%m %H:%M}"
        if entry.amount_minor:
            what += f" ({amount(entry.amount_minor, business.currency)})"
        out.append(HistoryEntry(at=entry.created_at, what=what, who=who or ""))
    for n in await db.scalars(
        select(Notification)
        .where(Notification.booking_id == booking.id)
        .order_by(Notification.send_at)
    ):
        out.append(
            HistoryEntry(
                at=n.send_at,
                what=("Mensaje cancelado: " if n.cancelled else "Mensaje: ") + n.body[:120],
                who="",
            )
        )
    if booking.cancelled_at is not None:
        out.append(
            HistoryEntry(
                at=booking.cancelled_at,
                what="Cancelado" + (f": {booking.cancel_reason}" if booking.cancel_reason else ""),
                who="",
            )
        )
    out.sort(key=lambda e: e.at)
    return out


# The daily checklist


@router.get("/api/checklist")
async def checklist(
    user: CurrentUser, db: DbSession, day: date | None = None
) -> list[ChecklistItemRead]:
    """The opening and closing items with that day's ticks (today by default)."""
    business = await _business(db, user)
    day = day or local_day(business, now())
    items = list(
        await db.scalars(
            select(ChecklistItem)
            .where(ChecklistItem.business_id == business.id)
            .order_by(ChecklistItem.part.desc(), ChecklistItem.sort_order, ChecklistItem.id)
        )
    )
    ticks = {
        t.item_id: t
        for t in await db.scalars(
            select(ChecklistTick).where(
                ChecklistTick.item_id.in_([i.id for i in items] or [0]), ChecklistTick.day == day
            )
        )
    }
    return [
        ChecklistItemRead(
            id=i.id,
            text=i.text,
            part=i.part,
            done=i.id in ticks,
            by=ticks[i.id].by if i.id in ticks else "",
            done_at=ticks[i.id].created_at if i.id in ticks else None,
        )
        for i in items
    ]


@router.post("/api/checklist", status_code=status.HTTP_201_CREATED)
async def add_checklist_item(
    body: ChecklistItemIn, user: OwnerUser, db: DbSession
) -> ChecklistItemRead:
    count = await db.scalar(
        select(func.count(ChecklistItem.id)).where(ChecklistItem.business_id == user.business_id)
    )
    if (count or 0) >= 40:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "too_many")
    item = ChecklistItem(
        business_id=user.business_id, text=body.text, part=body.part, sort_order=count or 0
    )
    db.add(item)
    await db.commit()
    return ChecklistItemRead(
        id=item.id, text=item.text, part=item.part, done=False, by="", done_at=None
    )


@router.delete(
    "/api/checklist/{item_id}", status_code=status.HTTP_204_NO_CONTENT, responses=NOT_FOUND
)
async def delete_checklist_item(item_id: int, user: OwnerUser, db: DbSession) -> None:
    item = await db.scalar(
        select(ChecklistItem).where(
            ChecklistItem.id == item_id, ChecklistItem.business_id == user.business_id
        )
    )
    if item is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "item_not_found")
    await db.delete(item)
    await db.commit()


@router.post("/api/checklist/{item_id}/tick", responses=NOT_FOUND)
async def tick_checklist_item(
    item_id: int, body: ChecklistTickIn, user: CurrentUser, db: DbSession
) -> ChecklistItemRead:
    item = await db.scalar(
        select(ChecklistItem).where(
            ChecklistItem.id == item_id, ChecklistItem.business_id == user.business_id
        )
    )
    if item is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "item_not_found")
    tick = await db.scalar(
        select(ChecklistTick).where(ChecklistTick.item_id == item.id, ChecklistTick.day == body.day)
    )
    if body.done and tick is None:
        tick = ChecklistTick(item_id=item.id, day=body.day, by=user.full_name or user.email)
        db.add(tick)
    elif not body.done and tick is not None:
        await db.delete(tick)
        tick = None
    await db.commit()
    return ChecklistItemRead(
        id=item.id,
        text=item.text,
        part=item.part,
        done=tick is not None,
        by=tick.by if tick else "",
        done_at=tick.created_at if tick else None,
    )


@router.get("/api/checklist/history")
async def checklist_history(
    user: CurrentUser, db: DbSession, days: Annotated[int, Query(ge=1, le=90)] = 30
) -> list[ChecklistDay]:
    """For each of the last days, how many items were ticked of how many."""
    business = await _business(db, user)
    today = local_day(business, now())
    items = list(
        await db.scalars(select(ChecklistItem.id).where(ChecklistItem.business_id == business.id))
    )
    counts = dict(
        (
            await db.execute(
                select(ChecklistTick.day, func.count(ChecklistTick.id))
                .where(
                    ChecklistTick.item_id.in_(items or [0]),
                    ChecklistTick.day > today - timedelta(days=days),
                )
                .group_by(ChecklistTick.day)
            )
        ).all()
    )
    return [
        ChecklistDay(day=d, done=counts.get(d, 0), total=len(items))
        for d in (today - timedelta(days=n) for n in range(days))
    ]


# Copying hours, budgets, message previews and search


@router.post("/api/resources/{resource_id}/hours/copy", responses=NOT_FOUND)
async def copy_hours(
    resource_id: int, body: HoursCopy, user: OwnerUser, db: DbSession
) -> dict[str, int]:
    """Give the professional's weekly hours to the others listed, replacing theirs."""
    ids = set(
        await db.scalars(
            select(Resource.id).where(
                Resource.business_id == user.business_id, Resource.id.in_([resource_id, *body.to])
            )
        )
    )
    if resource_id not in ids:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "resource_not_found")
    targets = [r for r in dict.fromkeys(body.to) if r in ids and r != resource_id]
    hours = list(
        await db.scalars(select(WorkingHours).where(WorkingHours.resource_id == resource_id))
    )
    for target in targets:
        for old in await db.scalars(select(WorkingHours).where(WorkingHours.resource_id == target)):
            await db.delete(old)
        await db.flush()
        for h in hours:
            db.add(
                WorkingHours(resource_id=target, weekday=h.weekday, starts=h.starts, ends=h.ends)
            )
    await db.commit()
    return {"copied": len(targets)}


@router.get("/api/expenses/budget")
async def expense_budget(
    user: CurrentUser,
    db: DbSession,
    month: Annotated[str | None, Query(pattern=r"^\d{4}-\d{2}$")] = None,
) -> BudgetRead:
    """Each category's budget for the month against what was spent, over budget marked."""
    business = await _business(db, user)
    today = local_day(business, now())
    label = month or f"{today.year}-{today.month:02d}"
    year, mon = int(label[:4]), int(label[5:])
    first = date(year, mon, 1)
    nxt = date(year + mon // 12, mon % 12 + 1, 1)
    spent = dict(
        (
            await db.execute(
                select(Expense.category, func.sum(Expense.amount_minor))
                .where(Expense.business_id == business.id, Expense.day >= first, Expense.day < nxt)
                .group_by(Expense.category)
            )
        ).all()
    )
    lines = [
        BudgetLine(
            category=category,
            budget_minor=budget,
            spent_minor=int(spent.get(category, 0) or 0),
            over=int(spent.get(category, 0) or 0) > budget,
        )
        for category, budget in sorted(business.expense_budgets.items())
    ]
    return BudgetRead(month=label, lines=lines)


@router.get("/api/business/message-previews")
async def message_previews(
    user: CurrentUser, db: DbSession, settings: AppSettings
) -> list[MessagePreview]:
    """How each automatic message reads, with an example customer and the first service."""
    business = await _business(db, user)
    service = await db.scalar(
        select(Service)
        .where(Service.business_id == business.id, Service.is_active)
        .order_by(Service.sort_order, Service.id)
    )
    service_name = service.name if service else "Corte"
    local = (
        (now() + timedelta(days=1))
        .astimezone(ZoneInfo(business.timezone))
        .replace(hour=10, minute=0)
    )
    weekdays = ["lun", "mar", "mié", "jue", "vie", "sáb", "dom"]
    when = f"{weekdays[local.weekday()]} {local.day}/{local.month} 10:00"
    what = f"{service_name} en {business.name}, {when}"
    link = f"{settings.public_web_url.rstrip('/')}/turno/EJEMPLO"
    own = f" {business.booked_message}" if business.booked_message else ""
    sign = f"\n{business.message_signature}" if business.message_signature else ""
    reminder = business.reminder_message or "Te esperamos."
    previews = [
        (
            "booked",
            "Turno reservado",
            f"Hola Ana, tu turno de {what} está confirmado.{own} Tu reserva: {link}",
        ),
        ("reminder", "Recordatorio", f"Hola Ana, te recordamos tu turno de {what}. {reminder}"),
        (
            "deposit",
            "Pedido de seña",
            f"Hola Ana, para confirmar {what} falta la seña. Pagala acá: {link}",
        ),
        (
            "moved",
            "Cambio de horario",
            f"Hola Ana, tu turno de {service_name} en {business.name} pasó a {when}.",
        ),
        (
            "cancelled",
            "Cancelación",
            f"Hola Ana, se canceló tu turno de {what}. {business.cancelled_message}".strip(),
        ),
        (
            "review",
            "Pedido de opinión",
            f"Hola Ana, ¿cómo te fue en {business.name}? Contanos acá: {link}",
        ),
        (
            "thanks",
            "Agradecimiento",
            f"Hola Ana, {business.thanks_message or 'gracias por venir'}.",
        ),
    ]
    if business.birthday_greeting:
        previews.append(
            (
                "birthday",
                "Cumpleaños",
                f"Hola Ana, {business.birthday_message or '¡feliz cumpleaños!'}",
            )
        )
    if business.winback_days and business.winback_percent:
        previews.append(
            (
                "winback",
                "Reactivación",
                f"Hola Ana, te extrañamos en {business.name}. Volvé con "
                f"{business.winback_percent}% de descuento usando el código VOLVEXXXXX "
                "en los próximos 30 días.",
            )
        )
    if business.away_message:
        previews.append(("away", "Fuera de horario", business.away_message))
    return [MessagePreview(kind=k, label=label, body=body + sign) for k, label, body in previews]


@router.get("/api/search")
async def search(
    user: CurrentUser, db: DbSession, q: Annotated[str, Query(min_length=2, max_length=60)]
) -> list[SearchHit]:
    """Customers by name, phone or email, their next bookings, services, products and the team,
    20 of each at most."""
    business = await _business(db, user)
    like = f"%{q.strip()}%"
    digits = re.sub(r"\D", "", q)
    tz = ZoneInfo(business.timezone)
    hits: list[SearchHit] = []
    customers = list(
        await db.scalars(
            select(Customer)
            .where(
                Customer.business_id == business.id,
                or_(
                    Customer.full_name.ilike(like),
                    Customer.email.ilike(like),
                    Customer.phone.contains(digits) if len(digits) >= 3 else Customer.id < 0,
                ),
            )
            .order_by(Customer.full_name)
            .limit(20)
        )
    )
    hits += [
        SearchHit(kind="customer", id=c.id, title=c.full_name, detail=c.phone) for c in customers
    ]
    if customers:
        at = now()
        rows = await db.execute(
            select(Booking, Customer.full_name, Service.name)
            .join(Customer, Customer.id == Booking.customer_id)
            .join(Service, Service.id == Booking.service_id)
            .where(
                Booking.customer_id.in_([c.id for c in customers]),
                Booking.starts_at >= at - timedelta(hours=2),
                holds_time(at),
            )
            .order_by(Booking.starts_at)
            .limit(20)
        )
        for b, name, service in rows.all():
            local = b.starts_at.astimezone(tz)
            hits.append(
                SearchHit(
                    kind="booking",
                    id=b.id,
                    title=f"{name}: {service}",
                    detail=f"{local:%d/%m %H:%M}",
                    at=b.starts_at,
                )
            )
    for s in await db.scalars(
        select(Service)
        .where(Service.business_id == business.id, Service.name.ilike(like))
        .limit(20)
    ):
        hits.append(
            SearchHit(
                kind="service",
                id=s.id,
                title=s.name,
                detail=amount(s.price_minor, business.currency),
            )
        )
    for p in await db.scalars(
        select(Product)
        .where(
            Product.business_id == business.id,
            or_(Product.name.ilike(like), Product.code.ilike(like)),
        )
        .limit(20)
    ):
        hits.append(
            SearchHit(
                kind="product",
                id=p.id,
                title=p.name,
                detail=amount(p.price_minor, business.currency)
                + ("" if p.stock is None else f" · {p.stock} en stock"),
            )
        )
    for r in await db.scalars(
        select(Resource)
        .where(Resource.business_id == business.id, Resource.name.ilike(like))
        .limit(20)
    ):
        hits.append(SearchHit(kind="resource", id=r.id, title=r.name, detail=r.kind))
    return hits


# Rules run when bookings are read: pencilled bookings and unconfirmed ones free their time.


async def free_lapsed(db: AsyncSession, at: datetime) -> None:
    from app.models import CancelledBy, NotificationKind

    pencilled = await db.scalars(
        select(Booking).where(
            Booking.tentative_until.is_not(None),
            Booking.tentative_until <= at,
            Booking.status == BookingStatus.CONFIRMED,
        )
    )
    freed: list[Booking] = []
    for booking in pencilled:
        booking.status = BookingStatus.CANCELLED
        booking.cancelled_at = at
        booking.cancel_reason = "Lápiz vencido"
        booking.cancelled_by = CancelledBy.BUSINESS
        booking.tentative_until = None
        freed.append(booking)
    # Asked to confirm and didn't, with the business's hours before the start gone by.
    asked = (
        select(Notification.booking_id)
        .where(Notification.kind == NotificationKind.CONFIRM_ASK, Notification.send_at <= at)
        .scalar_subquery()
    )
    unconfirmed = await db.execute(
        select(Booking, Business)
        .join(Business, Business.id == Booking.business_id)
        .where(
            Business.unconfirmed_release_hours > 0,
            Booking.status == BookingStatus.CONFIRMED,
            Booking.attendance_confirmed_at.is_(None),
            Booking.starts_at > at,
            Booking.id.in_(asked),
        )
    )
    for booking, business in unconfirmed.all():
        if booking.starts_at - timedelta(hours=business.unconfirmed_release_hours) > at:
            continue
        booking.status = BookingStatus.CANCELLED
        booking.cancelled_at = at
        booking.cancel_reason = "No confirmó"
        booking.cancelled_by = CancelledBy.BUSINESS
        freed.append(booking)
        customer = await db.get(Customer, booking.customer_id)
        if customer is not None:
            await queue(
                db,
                business,
                customer,
                NotificationKind.CANCELLED,
                f"Hola {customer.full_name.split()[0]}, como no confirmaste tu turno en "
                f"{business.name} lo liberamos. Si querés, podés reservar otro.",
                at,
                booking,
            )
    await _after_freed(db, freed, at)


async def _after_freed(db: AsyncSession, freed: list[Booking], at: datetime) -> None:
    """A booking freed by a rule: no reminder for it, its credits back, and whoever waits for
    that time hears about it."""
    from app.config import get_settings
    from app.notify import cancel_reminders, offer_freed_time
    from app.sales import release_credits

    for booking in freed:
        await cancel_reminders(db, booking, at)
        await release_credits(db, booking)
        business = await db.get_one(Business, booking.business_id)
        await offer_freed_time(
            db,
            get_settings(),
            business,
            booking.service_id,
            booking.starts_at,
            at,
            booking.resource_id,
        )


async def check_overbook(db: AsyncSession, business: Business, starts_at: datetime) -> None:
    """409 overbook_off when the business takes no extra bookings, overbook_full when the day
    has as many as it allows."""
    if business.overbook_daily <= 0:
        raise HTTPException(status.HTTP_409_CONFLICT, "overbook_off")
    start, end = day_bounds(local_day(business, starts_at), ZoneInfo(business.timezone))
    taken = await db.scalar(
        select(func.count(Booking.id)).where(
            Booking.business_id == business.id,
            Booking.overbooked,
            Booking.starts_at >= start,
            Booking.starts_at < end,
            Booking.status.in_((BookingStatus.CONFIRMED, BookingStatus.COMPLETED)),
        )
    )
    if (taken or 0) >= business.overbook_daily:
        raise HTTPException(status.HTTP_409_CONFLICT, "overbook_full")


async def unpaid_charges(db: AsyncSession, customer_id: int) -> int:
    return int(
        await db.scalar(
            select(func.count(CustomerCharge.id)).where(
                CustomerCharge.customer_id == customer_id,
                CustomerCharge.paid_at.is_(None),
                CustomerCharge.waived_at.is_(None),
            )
        )
        or 0
    )


async def no_show_count(db: AsyncSession, customer_id: int) -> int:
    return int(
        await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.customer_id == customer_id, Booking.status == BookingStatus.NO_SHOW
            )
        )
        or 0
    )


async def new_customers_on(db: AsyncSession, business: Business, starts_at: datetime) -> int:
    """Online bookings for that local day by customers who never came."""
    start, end = day_bounds(local_day(business, starts_at), ZoneInfo(business.timezone))
    came = select(Booking.customer_id).where(
        Booking.business_id == business.id, Booking.status == BookingStatus.COMPLETED
    )
    return int(
        await db.scalar(
            select(func.count(Booking.id)).where(
                Booking.business_id == business.id,
                Booking.source == "online",
                Booking.starts_at >= start,
                Booking.starts_at < end,
                Booking.customer_id.not_in(came),
                holds_time(now()),
            )
        )
        or 0
    )


@router.put("/api/memberships/{membership_id}/partner", responses=NOT_FOUND)
async def set_membership_partner(
    membership_id: int, body: FamilyLink, user: CurrentUser, db: DbSession
) -> FamilyMember | None:
    """Share the membership with another customer (`family_of_id` is who); null stops sharing.
    The second person gets the same discount and visits. 422 same_person, 409
    already_member."""
    from app.models import Membership

    membership = await db.scalar(
        select(Membership).where(
            Membership.id == membership_id, Membership.business_id == user.business_id
        )
    )
    if membership is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "membership_not_found")
    if body.family_of_id is None:
        membership.partner_customer_id = None
        await db.commit()
        return None
    partner = await _customer(db, user.business_id, body.family_of_id)
    if partner.id == membership.customer_id:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "same_person")
    other = await db.scalar(
        select(Membership.id).where(
            Membership.id != membership.id,
            Membership.ended_at.is_(None),
            or_(Membership.customer_id == partner.id, Membership.partner_customer_id == partner.id),
        )
    )
    if other is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, "already_member")
    membership.partner_customer_id = partner.id
    await db.commit()
    return _member(partner)


async def tell_mentioned(db: AsyncSession, booking: Booking, note: str, by: str) -> int:
    """@Name in a booking's team note tells that professional (simulated, to their phone)."""
    mentions = {m.lower() for m in re.findall(r"@([\wáéíóúñÁÉÍÓÚÑ]+)", note)}
    if not mentions:
        return 0
    business = await db.get_one(Business, booking.business_id)
    tz = ZoneInfo(business.timezone)
    told = 0
    for resource in await db.scalars(
        select(Resource).where(Resource.business_id == business.id, Resource.is_active)
    ):
        if resource.name.split()[0].lower() not in mentions or not resource.phone:
            continue
        local = booking.starts_at.astimezone(tz)
        await staff_message(
            db,
            business,
            "mention",
            resource.phone,
            f"{by} te mencionó en el turno del {local:%d/%m %H:%M}: {note[:300]}",
        )
        told += 1
    return told
