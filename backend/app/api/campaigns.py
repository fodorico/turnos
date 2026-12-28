"""Promotional messages to customers who said yes to promotions. Like every message here, they
go to the outbox: nothing is really sent yet."""

from datetime import timedelta
from typing import Any

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import select

from app.api.customers import _stats, inactive_since
from app.auth import CurrentUser, DbSession, OwnerUser
from app.bookings import now
from app.models import Business, Campaign, Customer, NotificationKind
from app.notify import first_called, queue
from app.schemas import AudienceRead, CampaignAudience, CampaignCreate, CampaignRead, ErrorRead

router = APIRouter(prefix="/api/campaigns", tags=["campaigns"])

# One campaign reaches at most this many customers.
MAX_RECIPIENTS = 2000


async def _audience(db: DbSession, business_id: int, audience: CampaignAudience) -> list[Customer]:
    """Who a campaign reaches: customers who accept promotions and aren't blocked, with the
    tag, and inactive for the days, when given."""
    query: Any = _stats().where(
        Customer.business_id == business_id,
        Customer.accepts_marketing,
        Customer.blocked.is_(False),
    )
    if audience.tag:
        query = query.where(Customer.tags.contains([audience.tag]))
    if audience.inactive_days is not None:
        query = query.having(inactive_since(now() - timedelta(days=audience.inactive_days)))
    rows = (await db.execute(query.order_by(Customer.id).limit(MAX_RECIPIENTS + 1))).all()
    return [row[0] for row in rows]


async def audience_for(
    db: DbSession, business: Business, tag: str | None, inactive_days: int | None
) -> list[Customer]:
    return await _audience(db, business.id, CampaignAudience(tag=tag, inactive_days=inactive_days))


@router.get("")
async def list_campaigns(user: CurrentUser, db: DbSession) -> list[CampaignRead]:
    campaigns = await db.scalars(
        select(Campaign)
        .where(Campaign.business_id == user.business_id)
        .order_by(Campaign.id.desc())
        .limit(100)
    )
    return [CampaignRead.model_validate(item) for item in campaigns]


@router.post("/audience", responses={403: {"model": ErrorRead}})
async def count_audience(body: CampaignAudience, user: OwnerUser, db: DbSession) -> AudienceRead:
    """How many customers a campaign with these filters would reach, before sending it."""
    return AudienceRead(recipients=len(await _audience(db, user.business_id, body)))


@router.post(
    "",
    status_code=status.HTTP_201_CREATED,
    responses={
        403: {"model": ErrorRead},
        422: {"model": ErrorRead, "description": "no_recipients or too_many_recipients"},
    },
)
async def send_campaign(body: CampaignCreate, user: OwnerUser, db: DbSession) -> CampaignRead:
    """Queue the message for each customer the filters reach, now. {nombre} becomes their first
    name. Each message ends saying how to stop getting promotions."""
    business = await db.get_one(Business, user.business_id)
    customers = await _audience(db, business.id, body)
    if not customers:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "no_recipients")
    if len(customers) > MAX_RECIPIENTS:
        raise HTTPException(status.HTTP_422_UNPROCESSABLE_CONTENT, "too_many_recipients")
    at = now()
    send_at = body.send_at if body.send_at is not None and body.send_at > at else at
    sent = []
    for customer in customers:
        first = first_called(customer)
        text = body.body.replace("{nombre}", first)
        notification = await queue(
            db,
            business,
            customer,
            NotificationKind.CAMPAIGN,
            f"{text}\n{business.name}. Si no querés recibir más promociones, respondé BAJA.",
            send_at,
        )
        sent.append(notification.id)
    campaign = Campaign(
        business_id=business.id,
        body=body.body,
        tag=body.tag,
        inactive_days=body.inactive_days,
        recipients=len(customers),
        send_at=send_at if send_at > at else None,
        customer_ids=[c.id for c in customers],
        notification_ids=sent,
    )
    db.add(campaign)
    await db.commit()
    return CampaignRead.model_validate(campaign)
