"""Database tables. Every model must be importable from here so Alembic can see it.

Each business is a tenant: everything below a business (people, services, resources, customers,
bookings) carries its business_id, and no query from the panel crosses it."""

import secrets
from datetime import date, datetime, time
from enum import StrEnum
from typing import Any

from sqlalchemy import (
    BigInteger,
    CheckConstraint,
    Column,
    Date,
    DateTime,
    Enum,
    Float,
    ForeignKey,
    Integer,
    LargeBinary,
    SmallInteger,
    String,
    Table,
    Time,
    UniqueConstraint,
    func,
    text,
)
from sqlalchemy.dialects.postgresql import ARRAY, JSONB, ExcludeConstraint
from sqlalchemy.orm import Mapped, mapped_column, relationship

from app.db import Base

CODE_LETTERS = "ACDEFGHJKLMNPQRTUVWXY34679"


def booking_code() -> str:
    """Six letters and digits that can't be mistaken for each other when read aloud."""
    return "".join(secrets.choice(CODE_LETTERS) for _ in range(6))


def _enum(enum: type[StrEnum], length: int) -> Enum:
    """Stored as its value in a VARCHAR with a CHECK constraint, so adding a member needs no
    PostgreSQL enum migration."""
    return Enum(
        enum,
        native_enum=False,
        create_constraint=True,
        length=length,
        values_callable=lambda members: [member.value for member in members],
        validate_strings=True,
    )


class Role(StrEnum):
    OWNER = "owner"
    STAFF = "staff"


class NoShowRule(StrEnum):
    # The service's deposit, or half the price where it takes none, even for trusted customers.
    DEPOSIT = "deposit"
    BLOCK = "block"


class Business(Base):
    """Anyone who takes bookings: a clinic, a barber, a padel club, a rehearsal room. Customers
    book on its public page, /{slug}."""

    __tablename__ = "businesses"
    __table_args__ = (
        CheckConstraint("slot_step_minutes > 0", name="slot_step_positive"),
        CheckConstraint("min_notice_minutes >= 0", name="min_notice_not_negative"),
        CheckConstraint("max_days_ahead > 0", name="max_days_ahead_positive"),
        CheckConstraint("deposit_hold_minutes > 0", name="deposit_hold_positive"),
        CheckConstraint("cancel_until_hours >= 0", name="cancel_until_not_negative"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    name: Mapped[str] = mapped_column(String(80))
    slug: Mapped[str] = mapped_column(String(40), unique=True)
    # IANA time zone: working hours and the booking page are in its local time.
    timezone: Mapped[str] = mapped_column(String(64))
    # ISO 4217; every amount of the business is in minor units of it.
    currency: Mapped[str] = mapped_column(String(3))
    # Bookable start times fall every this many minutes from the start of each working range.
    slot_step_minutes: Mapped[int] = mapped_column(default=15)
    # How long before a start time a customer can still book it.
    min_notice_minutes: Mapped[int] = mapped_column(default=60)
    max_days_ahead: Mapped[int] = mapped_column(default=60)
    # How long a booking keeps its time while its deposit isn't paid.
    deposit_hold_minutes: Mapped[int] = mapped_column(default=30)
    # Until how many hours before the start a customer can cancel or move a booking with its link
    # and keep the deposit (the business returns it; this app never holds the money).
    cancel_until_hours: Mapped[int] = mapped_column(default=24)
    # Online bookings wait for the business to accept them before they count (or ask a deposit).
    requires_approval: Mapped[bool] = mapped_column(default=False)
    # How many hours before the start the customer gets a reminder; 0 sends none.
    reminder_hours: Mapped[int] = mapped_column(default=24)
    # The secret in the address of the business's calendar feed (.ics); null until asked for.
    calendar_token: Mapped[str | None] = mapped_column(String(64), unique=True)
    # What customers see on the booking page.
    description: Mapped[str] = mapped_column(String(500), default="")
    address: Mapped[str] = mapped_column(String(200), default="")
    phone: Mapped[str] = mapped_column(String(32), default="")
    whatsapp: Mapped[str] = mapped_column(String(32), default="")
    instagram: Mapped[str] = mapped_column(String(60), default="")
    # Loyalty card: every that many visits a customer comes to earns the reward (0 is no card).
    loyalty_visits: Mapped[int] = mapped_column(default=0, server_default="0")
    loyalty_reward: Mapped[str] = mapped_column(String(120), default="", server_default="")
    # Customers booking online can pay the whole price instead of the deposit.
    allow_full_payment: Mapped[bool] = mapped_column(default=False, server_default="false")
    # After that many no-shows (0 is off), a customer booking online always pays a deposit, or
    # can't book online at all.
    no_show_limit: Mapped[int] = mapped_column(default=0, server_default="0")
    # At most that many upcoming bookings per customer online (0 is off), against abuse.
    max_active_bookings: Mapped[int] = mapped_column(default=0, server_default="0")
    # Rules customers accept when booking online (cancellations, arriving late); empty asks
    # nothing.
    booking_policy: Mapped[str] = mapped_column(String(1000), default="", server_default="")
    # How many times a customer can move a booking with their link; 0 is no limit.
    max_moves: Mapped[int] = mapped_column(default=0, server_default="0")
    # Online bookings need an email.
    require_email: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The page asks the customer's birthday when booking (optional for them).
    ask_birthday: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The page asks how the customer heard of the business (optional for them).
    ask_heard_from: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The business's tax number (CUIT, RFC, NIF...), for its receipts; empty shows none.
    tax_id: Mapped[str] = mapped_column(String(30), default="", server_default="")
    # A picture for the top of its page, as an https address; empty is none.
    cover_url: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # Phrases the team taps to add to a booking's internal note, in order.
    note_templates: Mapped[list[str]] = mapped_column(
        ARRAY(String(120)), default=list, server_default="{}"
    )
    # Words added to the first confirmation a new customer gets; empty adds none.
    welcome_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # A customer who cancels later than this many hours before loses the deposit; 0 always
    # gets it back.
    refund_until_hours: Mapped[int] = mapped_column(default=0, server_default="0")
    # A code customers need to book online (a private page); empty is open to everyone.
    booking_code: Mapped[str] = mapped_column(String(30), default="", server_default="")
    # The booking form asks for the customer's health insurance (optional for them).
    ask_insurance: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The booking form asks for the customer's ID number (DNI), required when on.
    ask_document: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Online bookings starting within this many hours cost last_minute_percent less; 0 is off.
    last_minute_hours: Mapped[int] = mapped_column(default=0, server_default="0")
    last_minute_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # The most online bookings one customer can have in a calendar month; 0 is no limit.
    monthly_limit: Mapped[int] = mapped_column(default=0, server_default="0")
    # The booking form asks for someone to call in an emergency (gyms, clinics, kids' classes).
    ask_emergency: Mapped[bool] = mapped_column(default=False, server_default="false")
    # A line added at the end of every message, like "Estudio Sol, Palermo".
    message_signature: Mapped[str] = mapped_column(String(80), default="", server_default="")
    # Reminders, review requests and promotions wait for the morning between these local hours
    # (from quiet_from to quiet_until); equal hours is never quiet.
    quiet_from: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    quiet_until: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    # A new customer who books with someone's referral code gets this percent off that first
    # booking; 0 turns referrals off.
    referral_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # Confirmed bookings that ended become attended on their own when the agenda is read.
    auto_complete: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Prices include this tax (IVA), shown apart on the receipt; 0 shows nothing.
    tax_percent: Mapped[float] = mapped_column(Float, default=0, server_default="0")
    # How to pay by bank transfer (alias, CBU, holder), as the business wrote it; shown with
    # what's left to pay. Empty shows nothing.
    transfer_info: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # With approval on, trusted customers' online bookings are confirmed without waiting.
    trusted_skip_approval: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Paying the whole price online takes this percent off; 0 gives nothing.
    full_payment_discount_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # How late a customer can arrive and still be seen, said on the page; 0 says nothing.
    late_tolerance_minutes: Mapped[int] = mapped_column(default=0, server_default="0")
    # The booking form offers to ask for an invoice, with a tax ID.
    ask_invoice: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Customers book with whoever is free: the booking page doesn't offer to pick someone.
    hide_resource_choice: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Customers who cancel must say why.
    cancel_reason_required: Mapped[bool] = mapped_column(default=False, server_default="false")
    # A cancellation by the customer less than 24 hours before counts like a no-show.
    late_cancels_count: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Pictures of the place for its page, https links, at most 6.
    gallery: Mapped[list[str]] = mapped_column(
        ARRAY(String(300)), default=list, server_default="{}"
    )
    # What the booking page says when a day or the coming weeks have no free time.
    no_slots_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # Where customers who liked it can also review it on Google (https).
    google_review_url: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # The most bookings it takes online in one day, all services; 0 is no limit.
    daily_online_limit: Mapped[int] = mapped_column(default=0, server_default="0")
    # The review request goes out this many hours after the visit; 0 at once.
    review_delay_hours: Mapped[int] = mapped_column(default=0, server_default="0")
    # What the business means to spend a month, for its reports; 0 is none.
    expense_budget_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # One booking a day per customer online (bookings not cancelled or expired).
    one_per_day: Mapped[bool] = mapped_column(default=False, server_default="false")
    # From this many attended visits a customer shows as frequent in the agenda; 0 never.
    frequent_visits: Mapped[int] = mapped_column(default=0, server_default="0")
    # Tips the team suggests when charging, as percents of what's charged.
    tip_percents: Mapped[list[int]] = mapped_column(
        ARRAY(Integer), default=list, server_default="{}"
    )
    # Reasons a customer picks from when cancelling; empty asks in their own words.
    cancel_reasons: Mapped[list[str]] = mapped_column(
        ARRAY(String(80)), default=list, server_default="{}"
    )
    # Customers say they arrived from a screen at the door (its page /{slug}/llegue).
    door_check_in: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The business's own words added to the message when a booking is cancelled.
    cancelled_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # A notice at the top of the booking page (holidays, a new address); empty shows none.
    announcement: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # The business's own words after a visit, in place of the default thanks; empty uses it.
    thanks_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # The business's words on the page right after someone books; empty shows none.
    success_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # Reviews show on the business's page; off keeps them for the business only.
    show_reviews: Mapped[bool] = mapped_column(default=True, server_default="true")
    # The team section shows on the business's page; off hides it.
    show_team: Mapped[bool] = mapped_column(default=True, server_default="true")
    # Short phrases the team adds to a booking's note with one tap ("Trajo estudios").
    # The page says how many bookings the business already attended.
    show_count: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The page lists the session packages the business sells, to ask for one.
    show_packages: Mapped[bool] = mapped_column(default=False, server_default="false")
    # A welcome discount on a new customer's first online booking; 0 is none.
    first_visit_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # The page doesn't show the address (a home studio); customers get it once booked.
    hide_address: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The most online bookings a customer can make in a week, Monday to Sunday; 0 is no limit.
    weekly_limit: Mapped[int] = mapped_column(default=0, server_default="0")
    # A tag the customer gets by themselves after that many attended visits; empty is none.
    auto_tag: Mapped[str] = mapped_column(String(30), default="", server_default="")
    auto_tag_visits: Mapped[int] = mapped_column(default=0, server_default="0")
    # The most bookings going on at the same time across the business (a small space); 0 is
    # no limit.
    max_parallel: Mapped[int] = mapped_column(default=0, server_default="0")
    quick_notes: Mapped[list[str]] = mapped_column(
        ARRAY(String(60)), default=list, server_default="{}"
    )
    # With approval on, customers who already came book without waiting for it.
    returning_skip_approval: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Reminders end with a map link to the business's address.
    map_in_reminder: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Online bookings waiting for approval longer than this many hours expire; 0 waits forever.
    approval_expiry_hours: Mapped[int] = mapped_column(default=0, server_default="0")
    # A customer's first online booking in their birthday month takes this percent off; 0 none.
    birthday_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # What the business aims to take in a month from attended bookings, in minor units; 0 is none.
    monthly_goal_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # While on, customers can't book online; the business still books from the app.
    online_paused: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The last day of the pause; online bookings open again by themselves the day after.
    online_paused_until: Mapped[date | None] = mapped_column(Date, default=None)
    # A greeting on customers' birthdays, only to those who accept promotions; an empty message
    # uses the default one.
    birthday_greeting: Mapped[bool] = mapped_column(default=False, server_default="false")
    birthday_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # The business's own color, #RRGGBB, for its page in the web and the app; empty uses Turnos's.
    brand_color: Mapped[str] = mapped_column(String(7), default="", server_default="")
    # Questions customers ask, with the business's answers, for its page: [{question, answer}].
    faq: Mapped[list[dict[str, str]]] = mapped_column(JSONB, default=list, server_default="[]")
    # Messages the team sends often, ready to pick when writing to a customer on WhatsApp;
    # {nombre}, {dia} and {hora} are filled in with the booking's.
    quick_replies: Mapped[list[str]] = mapped_column(JSONB, default=list, server_default="[]")
    # Online, only times right before or after another booking, or at the start or end of a
    # stretch of hours, so the day has no small gaps nobody can book.
    compact_slots: Mapped[bool] = mapped_column(default=False, server_default="false")
    # This percent of the free times online stays hidden, the same ones each time; 0 shows all.
    look_busy_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # Booked with anyone, the booking goes to whoever has the fewest bookings that day.
    balance_team: Mapped[bool] = mapped_column(default=False, server_default="false")
    # What the place offers, from a fixed list ("wifi", "parking"), shown on the page.
    amenities: Mapped[list[str]] = mapped_column(JSONB, default=list, server_default="[]")
    # News on the page: [{"title": ..., "body": ..., "date": "2027-01-10"}], newest first.
    posts: Mapped[list[dict[str, str]]] = mapped_column(JSONB, default=list, server_default="[]")
    # Shortcuts at the top of the page: [{"label": "Me quiero cortar", "service_ids": [1, 2]}].
    shortcuts: Mapped[list[dict[str, object]]] = mapped_column(
        JSONB, default=list, server_default="[]"
    )
    # Where a service at the customer's place goes, with its surcharge:
    # [{"name": "Palermo", "surcharge_minor": 0}]; empty asks only for the address.
    zones: Mapped[list[dict[str, object]]] = mapped_column(JSONB, default=list, server_default="[]")
    # Gift card amounts people can buy on the page (simulated payment); empty sells none.
    gift_card_amounts: Mapped[list[int]] = mapped_column(JSONB, default=list, server_default="[]")
    # Session packages can be bought on the page (simulated payment).
    sell_packages: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Listed in /explorar, with its kind of business and its city.
    listed: Mapped[bool] = mapped_column(default=False, server_default="false")
    kind: Mapped[str] = mapped_column(String(60), default="", server_default="")
    city: Mapped[str] = mapped_column(String(80), default="", server_default="")
    # A message to the business's WhatsApp (simulated) when someone books online for today.
    same_day_alert: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The web panel signs out after this many minutes without use; 0 never.
    idle_logout_minutes: Mapped[int] = mapped_column(default=0, server_default="0")
    # The business's own fields on each customer's card ("Talle", "Tipo de piel").
    customer_fields: Mapped[list[str]] = mapped_column(JSONB, default=list, server_default="[]")
    # Walk-ins can join a line from /{slug}/fila.
    queue_enabled: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Online bookings made at least `early_days` ahead get this percent off; 0 is off.
    early_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    early_days: Mapped[int] = mapped_column(default=0, server_default="0")
    # A deposit that goes back on cancelling turns into the customer's credit instead.
    refund_as_credit: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Customers can say their booking looks for people to join (a match), listed on the page.
    open_matches: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The walk-in line: the most people at once (0 no limit), the last local time to join
    # ("HH:MM", empty any time), the day it was closed early, the minutes someone called has to
    # show up before they're taken off, and the minutes each one takes, for the wait.
    queue_max: Mapped[int] = mapped_column(default=0, server_default="0")
    queue_until: Mapped[str] = mapped_column(String(5), default="", server_default="")
    queue_closed_on: Mapped[date | None] = mapped_column(Date)
    queue_tolerance_minutes: Mapped[int] = mapped_column(default=0, server_default="0")
    queue_minutes_each: Mapped[int] = mapped_column(default=20, server_default="20")
    # Weekdays (Monday 0) it only takes walk-ins: no online bookings those days.
    walk_in_weekdays: Mapped[list[int]] = mapped_column(
        ARRAY(Integer), default=list, server_default="{}"
    )
    # Charges (simulated, kept as the customer's debt): cancelling online within
    # `late_cancel_hours` of the start, and not coming; the professional gets their percent.
    late_cancel_hours: Mapped[int] = mapped_column(default=0, server_default="0")
    late_cancel_fee_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    no_show_fee_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    fee_staff_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # A summary of the day and of the week to the owner's phone (simulated).
    daily_summary: Mapped[bool] = mapped_column(default=False, server_default="false")
    weekly_summary: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Fixed expenses of last month are copied into this one by themselves.
    auto_fixed_expenses: Mapped[bool] = mapped_column(default=False, server_default="false")
    # More places customers find the business, for its page; empty shows none.
    website: Mapped[str] = mapped_column(String(200), default="", server_default="")
    facebook: Mapped[str] = mapped_column(String(100), default="", server_default="")
    tiktok: Mapped[str] = mapped_column(String(100), default="", server_default="")
    # A second reminder this many hours before (2 for the same morning, say); 0 sends none.
    second_reminder_hours: Mapped[int] = mapped_column(default=0, server_default="0")
    # The business's own words added to the message that confirms a booking; empty adds none.
    booked_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # The business's own words added to every reminder; empty adds none.
    reminder_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # From this local time on, online bookings for the same day close; null keeps them open.
    same_day_until: Mapped[time | None] = mapped_column(Time)
    # How the business uses customers' data, in its own words, for its page; empty shows none.
    privacy_policy: Mapped[str] = mapped_column(String(3000), default="", server_default="")
    # How customers can pay at the business, as counter methods, for its page.
    accepted_methods: Mapped[list[str]] = mapped_column(JSONB, default=list, server_default="[]")
    no_show_rule: Mapped[NoShowRule] = mapped_column(
        _enum(NoShowRule, 10), default=NoShowRule.DEPOSIT, server_default="deposit"
    )
    # Tanda 121: rules against no-shows and debts, pencilled and extra bookings, tiers, NPS,
    # winning back customers, budgets by category and the answer outside opening hours.
    block_with_debt: Mapped[bool] = mapped_column(default=False, server_default="false")
    no_show_deposit_percent: Mapped[int] = mapped_column(
        SmallInteger, default=0, server_default="0"
    )
    no_show_deposit_cap_percent: Mapped[int] = mapped_column(
        SmallInteger, default=100, server_default="100"
    )
    unconfirmed_release_hours: Mapped[int] = mapped_column(
        SmallInteger, default=0, server_default="0"
    )
    new_customers_daily: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    new_customer_notice_hours: Mapped[int] = mapped_column(
        SmallInteger, default=0, server_default="0"
    )
    forgive_first_late_cancel: Mapped[bool] = mapped_column(default=False, server_default="false")
    pencil_hours: Mapped[int] = mapped_column(SmallInteger, default=24, server_default="24")
    overbook_daily: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    tier_silver_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    tier_gold_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    tier_silver_percent: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    tier_gold_percent: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    ask_nps: Mapped[bool] = mapped_column(default=False, server_default="false")
    winback_days: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    winback_percent: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    expense_budgets: Mapped[dict[str, int]] = mapped_column(
        JSONB, default=dict, server_default="{}"
    )
    away_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # Loyalty points: earned per 1000 of the currency of attended bookings (0 turns points off),
    # extra points for booking online, a visit in the birthday month and bringing a friend.
    points_per_thousand: Mapped[int] = mapped_column(default=0, server_default="0")
    points_online_bonus: Mapped[int] = mapped_column(default=0, server_default="0")
    points_birthday_bonus: Mapped[int] = mapped_column(default=0, server_default="0")
    points_referral_bonus: Mapped[int] = mapped_column(default=0, server_default="0")
    # What one point is worth when it becomes credit, in minor units, and the fewest points
    # that can be used at once.
    point_value_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    points_min_redeem: Mapped[int] = mapped_column(default=0, server_default="0")
    # Points go away after this many days without a visit; 0 keeps them.
    points_expire_days: Mapped[int] = mapped_column(default=0, server_default="0")
    # Credit for whoever brought a friend, once the friend's first visit is attended.
    referral_reward_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # The fewest the friend's first booking must cost for the referral discount.
    referral_min_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # Customers see their bookings, points and credit with a code sent to their phone.
    customer_portal: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The embeddable booking button: its words and color (#RRGGBB).
    embed_label: Mapped[str] = mapped_column(String(40), default="", server_default="")
    embed_color: Mapped[str] = mapped_column(String(7), default="", server_default="")
    # The "help me choose" guide: [{question, answers: [{label, service_ids}]}].
    finder: Mapped[list[dict[str, Any]]] = mapped_column(JSONB, default=list, server_default="[]")
    # The delay the team is running with, only on `delay_on` (the business's day).
    delay_minutes: Mapped[int] = mapped_column(default=0, server_default="0")
    delay_on: Mapped[date | None] = mapped_column()
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class Todo(Base):
    """Something the team has to do that isn't a booking: call a supplier, order stock."""

    __tablename__ = "todos"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    text: Mapped[str] = mapped_column(String(200))
    # Who it's for on the team; null is anyone.
    resource_id: Mapped[int | None] = mapped_column(ForeignKey("resources.id", ondelete="SET NULL"))
    due_on: Mapped[date | None] = mapped_column(Date)
    # A follow-up with a customer (call them that day); null is about no one.
    customer_id: Mapped[int | None] = mapped_column(ForeignKey("customers.id", ondelete="CASCADE"))
    done_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # "", "weekly" or "monthly": done, the next one is added.
    repeat: Mapped[str] = mapped_column(String(10), default="", server_default="")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class DayNote(Base):
    """A note for the team on one local day of the agenda: who covers, a delivery, a reminder."""

    __tablename__ = "day_notes"
    __table_args__ = (UniqueConstraint("business_id", "day"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    day: Mapped[date] = mapped_column(Date)
    body: Mapped[str] = mapped_column(String(500))
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), onupdate=func.now()
    )


class Closure(Base):
    """A stretch the whole business is closed (a holiday, vacations): nothing can be booked."""

    __tablename__ = "closures"
    __table_args__ = (CheckConstraint("starts_at < ends_at", name="starts_before_ends"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    starts_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    ends_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    reason: Mapped[str] = mapped_column(String(120), default="")


class User(Base):
    """Someone who runs a business in the panel: its owner, or staff."""

    __tablename__ = "users"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(ForeignKey("businesses.id", ondelete="CASCADE"))
    email: Mapped[str] = mapped_column(String(254), unique=True)
    full_name: Mapped[str] = mapped_column(String(120))
    password_hash: Mapped[str] = mapped_column(String(200))
    role: Mapped[Role] = mapped_column(_enum(Role, 10))
    is_active: Mapped[bool] = mapped_column(default=True)
    # The resource that is this person (a professional's own agenda), if any.
    resource_id: Mapped[int | None] = mapped_column(
        ForeignKey("resources.id", ondelete="SET NULL", use_alter=True, name="fk_users_resource")
    )
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())

    business: Mapped[Business] = relationship(lazy="raise")


class UserSession(Base):
    __tablename__ = "user_sessions"

    id: Mapped[int] = mapped_column(primary_key=True)
    user_id: Mapped[int] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    # SHA-256 of the token: a leaked table doesn't hand out sessions.
    token_hash: Mapped[str] = mapped_column(String(64), unique=True)
    expires_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())
    # The browser or app it was opened from, as it said (its User-Agent, cut short).
    device: Mapped[str] = mapped_column(String(200), default="", server_default="")


class LoginFailure(Base):
    """A wrong password for an email, kept for the login limit's window."""

    __tablename__ = "login_failures"

    id: Mapped[int] = mapped_column(primary_key=True)
    email: Mapped[str] = mapped_column(String(254), index=True)
    at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


service_resources = Table(
    "service_resources",
    Base.metadata,
    Column("service_id", ForeignKey("services.id", ondelete="CASCADE"), primary_key=True),
    Column("resource_id", ForeignKey("resources.id", ondelete="CASCADE"), primary_key=True),
)


class Resource(Base):
    """What a booking takes up for its length: a professional, a chair, a court, a room. One
    booking at a time each. `kind` is the business's own word for it ("Profesional", "Cancha")."""

    __tablename__ = "resources"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    kind: Mapped[str] = mapped_column(String(40), default="")
    # Its color in the agenda, #RRGGBB; empty is none.
    color: Mapped[str] = mapped_column(String(7), default="", server_default="")
    # The most bookings it takes online in one day; 0 is no limit. The team can book more.
    daily_limit: Mapped[int] = mapped_column(default=0, server_default="0")
    # The most bookings it takes online in a week, Monday to Sunday; 0 is no limit.
    weekly_limit: Mapped[int] = mapped_column(default=0, server_default="0")
    # Their phone, for the team to write to them; never shown on the page.
    phone: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # Its own revenue goal for the month, in minor units; 0 is none.
    monthly_goal_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # Their Instagram user, shown on the page's team; empty is none.
    instagram: Mapped[str] = mapped_column(String(60), default="", server_default="")
    # The most minutes of bookings it takes online in a day; 0 is no limit.
    daily_minutes: Mapped[int] = mapped_column(default=0, server_default="0")
    # The languages they speak, shown on the page ("Inglés").
    languages: Mapped[list[str]] = mapped_column(JSONB, default=list, server_default="[]")
    # Photos of their work (https links), shown on the page.
    portfolio: Mapped[list[str]] = mapped_column(JSONB, default=list, server_default="[]")
    # A message to their phone (simulated) for each new booking they get.
    notify_new: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The secret of their own calendar feed; null has none.
    calendar_token: Mapped[str | None] = mapped_column(String(64), unique=True)
    # Pay by the hour worked (from the time clock) and the monthly rent of their chair, for
    # the settlement; 0 is none.
    hourly_rate_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    chair_rent_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # The days it takes bookings, for someone who starts or leaves; null is open.
    available_from: Mapped[date | None] = mapped_column(Date)
    available_until: Mapped[date | None] = mapped_column(Date)
    # Off: only the team books with it, from the panel; the booking page doesn't show it.
    online: Mapped[bool] = mapped_column(default=True, server_default="true")
    # A picture of the professional, as an https address; empty is none.
    photo_url: Mapped[str] = mapped_column(String(300), default="", server_default="")
    is_active: Mapped[bool] = mapped_column(default=True)
    # The share of what it earns (bookings attended) that goes to the professional, in percent.
    commission_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # A few words about the professional for the booking page ("10 años cortando").
    bio: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # What they do best, shown as tags on the booking page (up to five).
    specialties: Mapped[list[str]] = mapped_column(
        ARRAY(String(30)), default=list, server_default="{}"
    )
    # Minutes to clean or get ready after each booking, on top of the service's own.
    cleanup_minutes: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    # The branch it works at; null is the business's only place.
    location_id: Mapped[int | None] = mapped_column(
        ForeignKey("locations.id", ondelete="SET NULL", name="resources_location_id_fkey"),
        index=True,
    )
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class WorkingHours(Base):
    """One range of a resource's weekly hours, in the business's local time. A day can have
    several (e.g. 9 to 13 and 15 to 19)."""

    __tablename__ = "working_hours"
    __table_args__ = (
        CheckConstraint("weekday BETWEEN 0 AND 6", name="weekday_range"),
        CheckConstraint("starts < ends", name="starts_before_ends"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    resource_id: Mapped[int] = mapped_column(
        ForeignKey("resources.id", ondelete="CASCADE"), index=True
    )
    # Monday is 0, as in Python's date.weekday().
    weekday: Mapped[int] = mapped_column(SmallInteger)
    starts: Mapped[time] = mapped_column(Time)
    ends: Mapped[time] = mapped_column(Time)


class SpecialHours(Base):
    """One range of a resource's hours on one date, in the business's local time. A date with any
    replaces the weekly hours that day: a Sunday opened for the holidays, a shorter Friday."""

    __tablename__ = "special_hours"
    __table_args__ = (CheckConstraint("starts < ends", name="special_starts_before_ends"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    resource_id: Mapped[int] = mapped_column(
        ForeignKey("resources.id", ondelete="CASCADE"), index=True
    )
    day: Mapped[date] = mapped_column(Date)
    starts: Mapped[time] = mapped_column(Time)
    ends: Mapped[time] = mapped_column(Time)


class TimeOff(Base):
    """A stretch a resource can't be booked: a holiday, a day off, a court under repair."""

    __tablename__ = "time_off"
    __table_args__ = (CheckConstraint("starts_at < ends_at", name="starts_before_ends"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    resource_id: Mapped[int] = mapped_column(
        ForeignKey("resources.id", ondelete="CASCADE"), index=True
    )
    starts_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    ends_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    reason: Mapped[str] = mapped_column(String(120), default="")
    # Asked by the professional and not approved yet: it blocks nothing until the owner does.
    pending: Mapped[bool] = mapped_column(default=False, server_default="false")


class DepositKind(StrEnum):
    NONE = "none"
    # deposit_value is an amount in minor units (capped at the price).
    FIXED = "fixed"
    # deposit_value is a percentage of the price, 1 to 100.
    PERCENT = "percent"


class Service(Base):
    """What a customer books: a haircut, a consultation, an hour of padel."""

    __tablename__ = "services"
    __table_args__ = (
        CheckConstraint("duration_minutes > 0", name="duration_positive"),
        CheckConstraint("buffer_minutes >= 0", name="buffer_not_negative"),
        CheckConstraint("price_minor >= 0", name="price_not_negative"),
        CheckConstraint("deposit_value >= 0", name="deposit_not_negative"),
        CheckConstraint(
            "deposit_kind <> 'percent' OR deposit_value <= 100", name="deposit_percent_range"
        ),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    description: Mapped[str] = mapped_column(String(500), default="")
    duration_minutes: Mapped[int]
    # Time after each booking that stays blocked: cleaning a room, getting ready for the next one.
    buffer_minutes: Mapped[int] = mapped_column(default=0)
    # Days after a visit to invite the customer back (0 sends nothing); only to those who accept
    # promotions.
    rebook_days: Mapped[int] = mapped_column(default=0, server_default="0")
    # Only for someone's first visit: online, a customer with an earlier booking that wasn't
    # cancelled or expired can't book it.
    new_customers_only: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Only for customers who already came once (a follow-up, a touch-up).
    returning_only: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Given online (a video call): the link the customer gets once booked; empty is in person.
    meeting_url: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # Shown first on the booking page, marked as recommended.
    featured: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Of a group class's places, how many can be booked online; 0 is all of them.
    online_capacity: Mapped[int] = mapped_column(default=0, server_default="0")
    # A group class goes ahead with at least this many people; the page says so. 0 is none.
    min_seats: Mapped[int] = mapped_column(default=0, server_default="0")
    # Only customers with this tag can book it online (members, students); empty is anyone.
    only_tag: Mapped[str] = mapped_column(String(30), default="", server_default="")
    # Online, only customers who already attended this other service can book it (a first
    # evaluation before the treatment).
    requires_service_id: Mapped[int | None] = mapped_column(
        ForeignKey("services.id", ondelete="SET NULL")
    )
    # Offered right after booking this one, as something to add (a treatment after a cut).
    suggest_service_id: Mapped[int | None] = mapped_column(
        ForeignKey("services.id", ondelete="SET NULL")
    )
    # The professional's commission for this service; 0 uses the professional's own.
    commission_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # A few words next to the price, like "por sesión" or "por persona".
    price_note: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # A short tag of the business's own on the page, like "-20%" or "Nuevo"; empty is none.
    badge: Mapped[str] = mapped_column(String(20), default="", server_default="")
    # Each customer books it online only once (a trial class, a free first consultation).
    once_per_customer: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The page doesn't say how long it takes (when it varies).
    hide_duration: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The most coming bookings of it a customer can have at once online; 0 is no limit.
    max_upcoming: Mapped[int] = mapped_column(default=0, server_default="0")
    # Its own minutes between possible start times; 0 uses the business's.
    slot_step_minutes: Mapped[int] = mapped_column(default=0, server_default="0")
    # Hours before its bookings that the reminder goes out; 0 uses the business's.
    reminder_hours: Mapped[int] = mapped_column(default=0, server_default="0")
    # Customers are asked to arrive this many minutes before; 0 says nothing.
    arrive_early_minutes: Mapped[int] = mapped_column(default=0, server_default="0")
    # The same customer books it again only this many days after their last one; 0 is any time.
    min_days_between: Mapped[int] = mapped_column(default=0, server_default="0")
    # A message this many days after the visit (care advice, a check-up); 0 sends none.
    followup_days: Mapped[int] = mapped_column(default=0, server_default="0")
    followup_message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # Online it starts only between these local times, both included; null is any time.
    starts_from: Mapped[time | None] = mapped_column(Time)
    starts_until: Mapped[time | None] = mapped_column(Time)
    # A picture of the service for the booking page (https only).
    photo_url: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # A video about it for the booking page (https only); empty is none.
    video_url: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # The deposit stays with the business whenever the customer cancels.
    deposit_non_refundable: Mapped[bool] = mapped_column(default=False, server_default="false")
    # What it includes, a line each, for the page.
    # Other words people search it by.
    keywords: Mapped[str] = mapped_column(String(200), default="", server_default="")
    includes: Mapped[list[str]] = mapped_column(
        ARRAY(String(80)), default=list, server_default="{}"
    )
    # Left off the page's list: it's booked only with its own link.
    unlisted: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The most people one booking of a group class can be for; 0 is up to the capacity.
    max_seats: Mapped[int] = mapped_column(default=0, server_default="0")
    # Given at the customer's place: booking asks for their address.
    at_home: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The business accepts each online booking of this service before it's taken.
    requires_approval: Mapped[bool] = mapped_column(default=False, server_default="false")
    # What the booking form says to write in the note, and whether the note is needed.
    note_hint: Mapped[str] = mapped_column(String(120), default="", server_default="")
    note_required: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Bookable only between these days, both included (a seasonal or new service); null is open.
    available_from: Mapped[date | None] = mapped_column(Date)
    available_until: Mapped[date | None] = mapped_column(Date)
    # The most online bookings of it a customer can have in one week; 0 is no limit.
    max_per_week: Mapped[int] = mapped_column(default=0, server_default="0")
    # Asks who the booking is for (a child, a pet) when it isn't the one booking.
    asks_attendee: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Only a first visit pays the deposit; customers who already came book without one.
    deposit_first_visit_only: Mapped[bool] = mapped_column(default=False, server_default="false")
    # A color for the agenda, as #RRGGBB; empty uses none.
    # The price before, shown crossed out on the booking page as an offer; 0, or no higher than
    # the price, shows none.
    was_price_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # Time before each booking that stays blocked: getting the room ready.
    buffer_before_minutes: Mapped[int] = mapped_column(default=0, server_default="0")
    # Online, only the first free time of each day.
    first_slot_only: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Online, only these start times ("09:00"); empty uses every step.
    fixed_times: Mapped[list[str]] = mapped_column(JSONB, default=list, server_default="[]")
    # Online, the customer can book the same time every week, up to this many weeks; 0 is off.
    weekly_repeat_max: Mapped[int] = mapped_column(default=0, server_default="0")
    # The page says "Consultar" in place of the price.
    price_hidden: Mapped[bool] = mapped_column(default=False, server_default="false")
    # What the customer agrees to before booking it (a consent); empty asks nothing.
    consent_text: Mapped[str] = mapped_column(String(1000), default="", server_default="")
    # Prices the customer can choose from, all at least the price ("pagá lo que puedas").
    price_options: Mapped[list[int]] = mapped_column(JSONB, default=list, server_default="[]")
    # The customer can attach a photo when booking (a reference).
    ask_photo: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Versions to choose one of, each adding minutes and price:
    # [{"name": "Pelo largo", "minutes": 15, "price_minor": 200000}].
    variants: Mapped[list[dict[str, object]]] = mapped_column(
        JSONB, default=list, server_default="[]"
    )
    # Online, the customer asks for a day and part of the day and the business gives the time.
    request_only: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Percent off for a booking of 2 people or more in a group class; 0 is none.
    group_discount_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # Only customers with an active membership book it online.
    members_only: Mapped[bool] = mapped_column(default=False, server_default="false")
    # What the team writes down after each visit of this service, to start from.
    team_note_template: Mapped[str] = mapped_column(String(500), default="", server_default="")
    # What to bring or how to get ready, on the page, the booking and its confirmation.
    prepare_text: Mapped[str] = mapped_column(String(300), default="", server_default="")
    color: Mapped[str] = mapped_column(String(7), default="", server_default="")
    # A group to show it under on the booking page ("Cortes", "Color"); empty shows it first.
    category: Mapped[str] = mapped_column(String(60), default="", server_default="")
    # Off: it isn't on the booking page and only the team books it, from the panel.
    online: Mapped[bool] = mapped_column(default=True, server_default="true")
    # The most online bookings it takes on one day (0: no limit); the panel isn't held to it.
    daily_limit: Mapped[int] = mapped_column(default=0, server_default="0")
    # The weekdays it's offered online (Monday is 0); empty is every day the business opens.
    weekdays: Mapped[list[int]] = mapped_column(ARRAY(Integer), default=list, server_default="{}")
    # What the customer should know before coming ("venir con el pelo seco"); goes with the
    # booking and its reminder.
    customer_note: Mapped[str] = mapped_column(String(500), default="", server_default="")
    # How long ahead it has to be booked online, in minutes; null uses the business's.
    min_notice_minutes: Mapped[int | None] = mapped_column()
    # How many days ahead it can be booked online; null uses the business's.
    max_days_ahead: Mapped[int | None] = mapped_column()
    # Its price is where it starts ("desde $10.000"): the final one depends on the work.
    price_from: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Up to how many hours before its start the customer can cancel or move it; null uses the
    # business's.
    cancel_until_hours: Mapped[int | None] = mapped_column()
    price_minor: Mapped[int] = mapped_column(BigInteger)
    deposit_kind: Mapped[DepositKind] = mapped_column(
        _enum(DepositKind, 10), default=DepositKind.NONE
    )
    deposit_value: Mapped[int] = mapped_column(BigInteger, default=0)
    # More than 1 makes it a group class: that many people share one time on the resource.
    capacity: Mapped[int] = mapped_column(default=1, server_default="1")
    # What to ask whoever books it: [{"label": "¿Primera vez?", "required": false}].
    questions: Mapped[list[dict[str, object]]] = mapped_column(JSONB, default=list)
    # Where it shows in lists, lowest first; equal ones go by when they were made.
    sort_order: Mapped[int] = mapped_column(default=0, server_default="0")
    is_active: Mapped[bool] = mapped_column(default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())

    resources: Mapped[list[Resource]] = relationship(secondary=service_resources, lazy="raise")

    def deposit_minor(self, price_minor: int | None = None, seats: int = 1) -> int:
        """The deposit this service asks for, in minor units, never more than the price: its own,
        or for `price_minor` when a discount lowered it or several people book. A fixed deposit
        is per person."""
        price = self.price_minor * seats if price_minor is None else price_minor
        match self.deposit_kind:
            case DepositKind.FIXED:
                return min(self.deposit_value * seats, price)
            case DepositKind.PERCENT:
                # Rounded half up to the minor unit.
                return (price * self.deposit_value + 50) // 100
            case _:
                return 0


class Customer(Base):
    """Someone who booked, known to one business by their phone."""

    __tablename__ = "customers"
    __table_args__ = (UniqueConstraint("business_id", "phone"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(ForeignKey("businesses.id", ondelete="CASCADE"))
    full_name: Mapped[str] = mapped_column(String(120))
    phone: Mapped[str] = mapped_column(String(32))
    email: Mapped[str | None] = mapped_column(String(254))
    # The business's own notes and labels ("alérgica al tinte", "VIP").
    notes: Mapped[str] = mapped_column(String(1000), default="")
    # Something the team must see on every booking (an allergy, a need); empty is none.
    alert: Mapped[str] = mapped_column(String(200), default="", server_default="")
    tags: Mapped[list[str]] = mapped_column(ARRAY(String(30)), default=list)
    # Blocked customers can't book online; trusted ones book without a deposit.
    blocked: Mapped[bool] = mapped_column(default=False)
    # What they like to be called, for the team.
    preferred_name: Mapped[str] = mapped_column(String(60), default="", server_default="")
    # Why they were blocked, for the team only.
    blocked_reason: Mapped[str] = mapped_column(String(120), default="", server_default="")
    # How they'd rather be reached: whatsapp, llamada, email or sms; empty is any.
    contact_preference: Mapped[str] = mapped_column(String(10), default="", server_default="")
    trusted: Mapped[bool] = mapped_column(default=False)
    # They said yes to promotions (ticking the box when booking, or telling the business);
    # campaigns only go to them.
    accepts_marketing: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Asked not to get any message: they're kept in the outbox as not sent.
    no_messages: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Their health insurance (obra social, prepaga) and member number, when the business asks.
    insurance: Mapped[str] = mapped_column(String(120), default="", server_default="")
    # Where they live, kept from their last booking at their place or typed by the team.
    address: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # The company they come from or bill to; empty is none.
    company: Mapped[str] = mapped_column(String(120), default="", server_default="")
    # Kept but out of the way: left off the list unless asked for.
    archived: Mapped[bool] = mapped_column(default=False, server_default="false")
    # A note for the customer themselves, shown on all their bookings; empty is none.
    public_note: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # Who to call in an emergency, with their phone, as they wrote it.
    emergency_contact: Mapped[str] = mapped_column(String(160), default="", server_default="")
    # The business's own fields: {"Talle": "M"}.
    fields: Mapped[dict[str, str]] = mapped_column(JSONB, default=dict, server_default="{}")
    # When they asked, from their booking's link, that their data be deleted.
    deletion_requested_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # Their code to bring friends: a friend's first booking with it gets the business's percent.
    referral_code: Mapped[str] = mapped_column(
        String(8), default=lambda: booking_code(), server_default=""
    )
    referred_by_id: Mapped[int | None] = mapped_column(
        ForeignKey("customers.id", ondelete="SET NULL")
    )
    # Who usually attends them: an online booking without a choice goes to them when free.
    preferred_resource_id: Mapped[int | None] = mapped_column(
        ForeignKey("resources.id", ondelete="SET NULL")
    )
    # Money in their favor at the business (a refund kept, a courtesy): it pays deposits online
    # first.
    credit_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # Loyalty points to spend; see PointEntry for how they came.
    points: Mapped[int] = mapped_column(default=0, server_default="0")
    # Whoever brought them already got the reward for it.
    referral_rewarded: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Their ID number (DNI), when the business asks for it.
    document: Mapped[str] = mapped_column(String(20), default="", server_default="")
    marketing_consent_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # Loyalty rewards they already got.
    rewards_used: Mapped[int] = mapped_column(default=0, server_default="0")
    # Their birthday without the year, for the greeting; the year is never asked.
    birth_month: Mapped[int | None] = mapped_column(SmallInteger)
    birth_day: Mapped[int | None] = mapped_column(SmallInteger)
    # Someone in their care (a child, a parent): bookings for them can be made from here.
    family_of_id: Mapped[int | None] = mapped_column(
        ForeignKey("customers.id", ondelete="SET NULL")
    )
    # When the win-back message went out, so it goes once per absence.
    winback_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class BookingStatus(StrEnum):
    # Holds its time until the business accepts or rejects it.
    PENDING_APPROVAL = "pending_approval"
    # Holds its time until hold_expires_at, waiting for the deposit.
    PENDING_DEPOSIT = "pending_deposit"
    CONFIRMED = "confirmed"
    CANCELLED = "cancelled"
    # The deposit didn't come in time and the time was freed.
    EXPIRED = "expired"
    COMPLETED = "completed"
    NO_SHOW = "no_show"


# Bookings in these states take up their resource's time.
ACTIVE_STATUSES = (
    BookingStatus.PENDING_APPROVAL,
    BookingStatus.PENDING_DEPOSIT,
    BookingStatus.CONFIRMED,
)


class BookingSource(StrEnum):
    ONLINE = "online"
    PANEL = "panel"


class CancelledBy(StrEnum):
    CUSTOMER = "customer"
    BUSINESS = "business"


class Booking(Base):
    __tablename__ = "bookings"
    __table_args__ = (
        CheckConstraint("starts_at < ends_at", name="starts_before_ends"),
        CheckConstraint("ends_at <= blocked_until", name="blocked_after_end"),
        CheckConstraint("deposit_minor <= price_minor", name="deposit_within_price"),
        CheckConstraint("seats >= 1", name="seats_positive"),
        # Two active bookings can never overlap on one resource, even when two customers book the
        # same time at once; only bookings of the same group class (same class_key) share it.
        # Pending bookings whose hold ran out are marked expired before each new booking, so they
        # don't keep the time.
        ExcludeConstraint(
            (Column("resource_id"), "="),
            (text("tstzrange(starts_at, blocked_until)"), "&&"),
            (text("coalesce(class_key, 'booking:' || id::text)"), "<>"),
            name="ex_bookings_no_overlap",
            using="gist",
            # A booking put over another one on purpose (an extra booking) doesn't count.
            where=text(
                "status IN ('pending_approval', 'pending_deposit', 'confirmed') AND NOT overbooked"
            ),
        ),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    service_id: Mapped[int] = mapped_column(ForeignKey("services.id"))
    resource_id: Mapped[int] = mapped_column(ForeignKey("resources.id"))
    customer_id: Mapped[int] = mapped_column(ForeignKey("customers.id"))
    starts_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    ends_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    # The end plus the service's extra time: until then nothing else fits on the resource.
    blocked_until: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    # People it's for; more than 1 only in a group class.
    seats: Mapped[int] = mapped_column(default=1, server_default="1")
    # Set for a group class: the service, resource and start it shares with the class's others.
    class_key: Mapped[str | None] = mapped_column(String(80), index=True)
    status: Mapped[BookingStatus] = mapped_column(_enum(BookingStatus, 20))
    source: Mapped[BookingSource] = mapped_column(_enum(BookingSource, 10))
    # Copied from the service when booked, so later price changes don't touch it.
    price_minor: Mapped[int] = mapped_column(BigInteger)
    deposit_minor: Mapped[int] = mapped_column(BigInteger)
    currency: Mapped[str] = mapped_column(String(3))
    deposit_paid: Mapped[bool] = mapped_column(default=False)
    # The deposit was paid and has to go back to the customer: the business cancelled, the
    # customer cancelled in time, or the payment came after the time was freed.
    refund_due: Mapped[bool] = mapped_column(default=False)
    hold_expires_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # SHA-256 of the token in the customer's link to see, cancel or move the booking.
    manage_token_hash: Mapped[str] = mapped_column(String(64), unique=True)
    note: Mapped[str] = mapped_column(String(500), default="")
    # The team's own note on the booking; the customer never sees it.
    staff_note: Mapped[str] = mapped_column(String(1000), default="", server_default="")
    # Why it was cancelled, in the words of whoever cancelled it; empty when nobody said.
    cancel_reason: Mapped[str] = mapped_column(String(200), default="", server_default="")
    # Where to go, for a service given at the customer's place.
    customer_address: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # How the customer said they heard of the business, when asked.
    heard_from: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # How many times the customer moved it with their link.
    move_count: Mapped[int] = mapped_column(default=0, server_default="0")
    # The link's origin it was booked from (?origen=instagram), for the reports.
    ref: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # The tax ID to invoice to, when the customer asked for an invoice.
    invoice_tax_id: Mapped[str] = mapped_column(String(20), default="", server_default="")
    # The team's own labels on the booking (first session, check-up, bring the X-ray).
    labels: Mapped[list[str]] = mapped_column(ARRAY(String(30)), default=list, server_default="{}")
    # Marked by the team to keep an eye on (a first visit, a tricky case).
    # Who on the team booked it from the panel, by name; empty for online bookings.
    created_by_name: Mapped[str] = mapped_column(String(120), default="", server_default="")
    flagged: Mapped[bool] = mapped_column(default=False, server_default="false")
    # A short code to tell the business over the phone or at the door; not secret.
    code: Mapped[str] = mapped_column(String(8), default=lambda: booking_code(), server_default="")
    # The customer said they're running this many minutes late, and when they said it.
    late_minutes: Mapped[int | None] = mapped_column()
    late_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # When the customer agreed to the service's consent.
    consent_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # The zone of a booking at the customer's place.
    zone: Mapped[str] = mapped_column(String(80), default="", server_default="")
    # Products to pick up at the visit, paid there: [{"id": 1, "name": ..., "quantity": 1,
    # "price_minor": ...}].
    products: Mapped[list[dict[str, object]]] = mapped_column(
        JSONB, default=list, server_default="[]"
    )
    # Places the customer looks for other people to join (a match), and a note; 0 is none.
    open_spots: Mapped[int] = mapped_column(default=0, server_default="0")
    open_note: Mapped[str] = mapped_column(String(200), default="", server_default="")
    # A tip the customer left online after the visit (simulated payment).
    online_tip_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # The phone of who the booking is for, when it isn't the one who booked; gets the reminder.
    attendee_phone: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # When the team marked the visit started and finished, to compare with what it should take.
    started_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    finished_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # Something the customer needs to come (a ramp, a quiet room), told when booking.
    access_need: Mapped[str] = mapped_column(String(200), default="", server_default="")
    # When the customer said, from their link, that they're on their way.
    on_the_way_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # Who it's for, when it isn't the customer who booked (a child, a pet).
    attendee_name: Mapped[str] = mapped_column(String(120), default="", server_default="")
    # When it was cancelled, by anyone.
    cancelled_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # When the customer accepted the business's booking policy, booking online.
    policy_accepted_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # The service's questions with the customer's answers: [{"question": …, "answer": …}].
    answers: Mapped[list[dict[str, str]]] = mapped_column(JSONB, default=list)
    # Extras added to the service, as they were when booked:
    # [{"id": …, "name": …, "price_minor": …, "minutes": …}]. Their minutes lengthen it.
    extras: Mapped[list[dict[str, object]]] = mapped_column(
        JSONB, default=list, server_default="[]"
    )
    extra_minutes: Mapped[int] = mapped_column(default=0, server_default="0")
    # What a price rule (a time with a different price) added to the price, or took off it.
    adjustment_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # The customer chose to pay the whole price online: deposit_minor is the price.
    paid_in_full: Mapped[bool] = mapped_column(default=False, server_default="false")
    # What was paid at the business (cash, transfer, card), tips aside.
    counter_paid_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # What a coupon took off the service's price (price_minor is already the discounted one).
    discount_minor: Mapped[int] = mapped_column(BigInteger, default=0)
    coupon_code: Mapped[str | None] = mapped_column(String(30))
    # A session of a package the customer bought, used for this booking: no deposit.
    customer_package_id: Mapped[int | None] = mapped_column(
        ForeignKey("customer_packages.id", ondelete="SET NULL")
    )
    # What a gift card paid of the deposit.
    gift_card_id: Mapped[int | None] = mapped_column(
        ForeignKey("gift_cards.id", ondelete="SET NULL")
    )
    gift_card_minor: Mapped[int] = mapped_column(BigInteger, default=0)
    # What the customer's credit at the business paid of the deposit.
    credit_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # A new time the business proposed; the customer accepts or declines it from their link.
    proposed_starts_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # Bookings made together as a weekly series ("turno fijo") share this id.
    series_id: Mapped[str | None] = mapped_column(String(32), index=True)
    # When the customer said, with their link, that they're coming.
    attendance_confirmed_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # When the customer said, with their link, that they're already at the business.
    arrived_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    cancelled_by: Mapped[CancelledBy | None] = mapped_column(_enum(CancelledBy, 10))
    # Pencilled in from the panel: it frees itself at this time unless confirmed.
    tentative_until: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # Booked over another booking on purpose from the panel.
    overbooked: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Part of the deposit given back (simulated).
    refunded_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), onupdate=func.now()
    )

    service: Mapped[Service] = relationship(lazy="raise")
    resource: Mapped[Resource] = relationship(lazy="raise")
    customer: Mapped[Customer] = relationship(lazy="raise")


class PaymentStatus(StrEnum):
    PENDING = "pending"
    APPROVED = "approved"
    REJECTED = "rejected"


class PaymentKind(StrEnum):
    # The deposit, or the whole price when the customer chose to pay it all.
    DEPOSIT = "deposit"
    # What was left after the deposit, paid online before the booking.
    REST = "rest"


class Payment(Base):
    """One attempt to pay a booking's deposit with the payment provider. The money goes straight
    from the customer to the business's own account at the provider; this app only reads the
    outcome."""

    __tablename__ = "payments"

    id: Mapped[int] = mapped_column(primary_key=True)
    booking_id: Mapped[int] = mapped_column(
        ForeignKey("bookings.id", ondelete="CASCADE"), index=True
    )
    provider: Mapped[str] = mapped_column(String(20))
    # Our id for this attempt, sent to the provider as its external reference.
    reference: Mapped[str] = mapped_column(String(64), unique=True)
    # The provider's id for the payment, once it reports one.
    provider_payment_id: Mapped[str | None] = mapped_column(String(64))
    amount_minor: Mapped[int] = mapped_column(BigInteger)
    currency: Mapped[str] = mapped_column(String(3))
    status: Mapped[PaymentStatus] = mapped_column(
        _enum(PaymentStatus, 10), default=PaymentStatus.PENDING
    )
    checkout_url: Mapped[str] = mapped_column(String(500))
    kind: Mapped[PaymentKind] = mapped_column(
        _enum(PaymentKind, 10), default=PaymentKind.DEPOSIT, server_default="deposit"
    )
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), onupdate=func.now()
    )


class NotificationKind(StrEnum):
    BOOKED = "booked"
    REQUESTED = "requested"
    CONFIRMED = "confirmed"
    DEPOSIT_REQUESTED = "deposit_requested"
    REMINDER = "reminder"
    MOVED = "moved"
    CANCELLED = "cancelled"
    REJECTED = "rejected"
    WAITLIST = "waitlist"
    REVIEW_REQUEST = "review_request"
    LOYALTY = "loyalty"
    CAMPAIGN = "campaign"
    REBOOK = "rebook"
    BIRTHDAY = "birthday"
    DEPOSIT_REMINDER = "deposit_reminder"
    # A message from the business to everyone booked on one day (a delay, a change).
    NOTICE = "notice"
    # The service's message some days after the visit.
    FOLLOWUP = "followup"
    # Asking tomorrow's customers to confirm they come.
    CONFIRM_ASK = "confirm_ask"
    # A year since their first visit.
    ANNIVERSARY = "anniversary"
    # Their session package ends soon.
    PACKAGE_ENDING = "package_ending"
    # Someone waiting in the line or the room is called in.
    CALLED = "called"
    # Their membership renews soon.
    MEMBERSHIP = "membership"
    # A fee for cancelling late or not coming was added to what they owe.
    CHARGE = "charge"


class Notification(Base):
    """A message to a customer, in the outbox. No provider is connected yet: a message counts as
    sent (simulated) once its time comes, and the business can read them all in the panel."""

    __tablename__ = "notifications"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(ForeignKey("customers.id", ondelete="CASCADE"))
    booking_id: Mapped[int | None] = mapped_column(
        ForeignKey("bookings.id", ondelete="CASCADE"), index=True
    )
    kind: Mapped[NotificationKind] = mapped_column(_enum(NotificationKind, 20))
    channel: Mapped[str] = mapped_column(String(20), default="whatsapp")
    to: Mapped[str] = mapped_column(String(254))
    body: Mapped[str] = mapped_column(String(1000))
    send_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    # A reminder for a booking that moved or was cancelled before it went out.
    # Not sent: the customer asked not to get messages.
    muted: Mapped[bool] = mapped_column(default=False, server_default="false")
    cancelled: Mapped[bool] = mapped_column(default=False)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class WaitlistEntry(Base):
    """A customer who wants a service on a day with no free time; they hear when one frees up."""

    __tablename__ = "waitlist"
    __table_args__ = (UniqueConstraint("service_id", "customer_id", "day"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    service_id: Mapped[int] = mapped_column(ForeignKey("services.id", ondelete="CASCADE"))
    customer_id: Mapped[int] = mapped_column(ForeignKey("customers.id", ondelete="CASCADE"))
    # The day they want, in the business's time zone.
    day: Mapped[date] = mapped_column(Date)
    # When in the day they'd rather come: "" any time, "morning" or "afternoon".
    part_of_day: Mapped[str] = mapped_column(String(10), default="", server_default="")
    # A request for a time on that day (the service takes requests), not a wait for a gap.
    request: Mapped[bool] = mapped_column(default=False, server_default="false")
    note: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # Waits for an earlier time than this booking of theirs, to move it there.
    booking_id: Mapped[int | None] = mapped_column(ForeignKey("bookings.id", ondelete="CASCADE"))
    notified_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    resource_id: Mapped[int | None] = mapped_column(ForeignKey("resources.id", ondelete="SET NULL"))
    from_hour: Mapped[int | None] = mapped_column(SmallInteger)
    until_hour: Mapped[int | None] = mapped_column(SmallInteger)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())

    service: Mapped[Service] = relationship(lazy="raise")
    customer: Mapped[Customer] = relationship(lazy="raise")


class Review(Base):
    """What a customer thought of a booking they came to: 1 to 5 stars and a comment. The business
    can hide one from its page or answer it publicly; it never edits it."""

    __tablename__ = "reviews"
    __table_args__ = (CheckConstraint("rating BETWEEN 1 AND 5", name="rating_1_to_5"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    booking_id: Mapped[int] = mapped_column(
        ForeignKey("bookings.id", ondelete="CASCADE"), unique=True
    )
    customer_id: Mapped[int] = mapped_column(ForeignKey("customers.id", ondelete="CASCADE"))
    rating: Mapped[int] = mapped_column(SmallInteger)
    comment: Mapped[str] = mapped_column(String(500), default="")
    # What they liked most, from a fixed list ("puntual", "atencion", "limpieza").
    praise: Mapped[list[str]] = mapped_column(JSONB, default=list, server_default="[]")
    hidden: Mapped[bool] = mapped_column(default=False)
    # The business's public answer; empty when it hasn't answered.
    reply: Mapped[str] = mapped_column(String(500), default="", server_default="")
    # Shown first on the booking page.
    pinned: Mapped[bool] = mapped_column(default=False, server_default="false")
    replied_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # "How likely are you to recommend us?", 0 to 10, when the business asks it.
    nps: Mapped[int | None] = mapped_column(SmallInteger)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class CouponKind(StrEnum):
    PERCENT = "percent"
    FIXED = "fixed"


class Coupon(Base):
    """A promo code customers type when booking online: a percentage or an amount off the price."""

    __tablename__ = "coupons"
    __table_args__ = (
        UniqueConstraint("business_id", "code"),
        CheckConstraint("value > 0", name="coupon_value_positive"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    # Stored in capitals; customers can type it any way.
    code: Mapped[str] = mapped_column(String(30))
    kind: Mapped[CouponKind] = mapped_column(_enum(CouponKind, 10))
    # A percentage (1 to 100) or an amount in minor units.
    value: Mapped[int] = mapped_column(BigInteger)
    # Only for these services; empty is every service.
    service_ids: Mapped[list[int]] = mapped_column(ARRAY(Integer), default=list)
    max_uses: Mapped[int | None] = mapped_column()
    uses: Mapped[int] = mapped_column(default=0)
    valid_until: Mapped[date | None] = mapped_column(Date)
    # Each customer (by phone) uses it once.
    once_per_customer: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Only for a customer's first booking.
    first_visit_only: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Shown on the booking page as a promotion anyone can use.
    public: Mapped[bool] = mapped_column(default=False, server_default="false")
    # The booking's price must reach this to use it; 0 is any price.
    min_price_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # The first local day it can be used; null is from now.
    valid_from: Mapped[date | None] = mapped_column(Date)
    # For a percentage: the most it takes off, in minor units; 0 is no cap.
    max_discount_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # How many times one customer can use it; 0 is no limit.
    max_uses_per_customer: Mapped[int] = mapped_column(default=0, server_default="0")
    # The weekdays of the booking it's good for, Monday 0; empty is every day.
    weekdays: Mapped[list[int]] = mapped_column(ARRAY(Integer), default=list, server_default="{}")
    # Only customers with this tag can use it (members, a campaign's list); empty is anyone.
    only_tag: Mapped[str] = mapped_column(String(30), default="", server_default="")
    is_active: Mapped[bool] = mapped_column(default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())

    def discount(self, price_minor: int) -> int:
        if self.kind == CouponKind.PERCENT:
            off = min(price_minor, (price_minor * self.value + 50) // 100)
            return min(off, self.max_discount_minor) if self.max_discount_minor > 0 else off
        return min(price_minor, self.value)


class Package(Base):
    """A bundle the business sells: a number of sessions of some services, for a price, to use
    within some days (e.g. 10 classes for 30 days)."""

    __tablename__ = "packages"
    __table_args__ = (CheckConstraint("sessions > 0", name="sessions_positive"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    service_ids: Mapped[list[int]] = mapped_column(ARRAY(Integer), default=list)
    sessions: Mapped[int] = mapped_column()
    price_minor: Mapped[int] = mapped_column(BigInteger)
    valid_days: Mapped[int] = mapped_column(default=30)
    is_active: Mapped[bool] = mapped_column(default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class CustomerPackage(Base):
    """A package a customer bought (paid to the business directly), with the sessions left."""

    __tablename__ = "customer_packages"
    __table_args__ = (CheckConstraint("sessions_left >= 0", name="sessions_left_not_negative"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(
        ForeignKey("customers.id", ondelete="CASCADE"), index=True
    )
    package_id: Mapped[int] = mapped_column(ForeignKey("packages.id", ondelete="CASCADE"))
    sessions_left: Mapped[int] = mapped_column()
    expires_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    # Bought by the customer on the booking page (simulated payment).
    online: Mapped[bool] = mapped_column(default=False, server_default="false")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())

    package: Mapped[Package] = relationship(lazy="raise")


class GiftCard(Base):
    """A code with a balance that pays deposits; the business sells it and gives the code."""

    __tablename__ = "gift_cards"
    __table_args__ = (
        UniqueConstraint("business_id", "code"),
        CheckConstraint("balance_minor >= 0", name="balance_not_negative"),
        CheckConstraint("balance_minor <= amount_minor", name="balance_within_amount"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    code: Mapped[str] = mapped_column(String(20))
    amount_minor: Mapped[int] = mapped_column(BigInteger)
    balance_minor: Mapped[int] = mapped_column(BigInteger)
    # Who it's for, as the business writes it on the card.
    recipient: Mapped[str] = mapped_column(String(120), default="")
    # A few words for whoever gets it, shown with its balance.
    message: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # The services it pays for; empty is any.
    service_ids: Mapped[list[int]] = mapped_column(
        ARRAY(Integer), default=list, server_default="{}"
    )
    expires_at: Mapped[date | None] = mapped_column(Date)
    is_active: Mapped[bool] = mapped_column(default=True)
    # Bought on the booking page (simulated payment).
    online: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Bought as a present: the code goes to them at that time (simulated).
    recipient_phone: Mapped[str] = mapped_column(String(32), default="", server_default="")
    deliver_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class Campaign(Base):
    """A promotional message sent (simulated, through the outbox) to the customers who accept
    promotions, all of them or those with a tag or who haven't come in a while."""

    __tablename__ = "campaigns"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    body: Mapped[str] = mapped_column(String(500))
    tag: Mapped[str | None] = mapped_column(String(30))
    inactive_days: Mapped[int | None]
    recipients: Mapped[int]
    send_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    cancelled_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    customer_ids: Mapped[list[int]] = mapped_column(JSONB, default=list, server_default="[]")
    notification_ids: Mapped[list[int]] = mapped_column(JSONB, default=list, server_default="[]")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class ResourcePrice(Base):
    """What a service costs with one professional, when it isn't the service's own price."""

    __tablename__ = "resource_prices"
    __table_args__ = (CheckConstraint("price_minor >= 0", name="resource_price_not_negative"),)

    service_id: Mapped[int] = mapped_column(
        ForeignKey("services.id", ondelete="CASCADE"), primary_key=True
    )
    resource_id: Mapped[int] = mapped_column(
        ForeignKey("resources.id", ondelete="CASCADE"), primary_key=True
    )
    price_minor: Mapped[int] = mapped_column(BigInteger)


class ServiceExtra(Base):
    """Something a customer can add to a service when booking (e.g. a hair wash): it adds to the
    price per person and, with minutes, to how long it takes."""

    __tablename__ = "service_extras"
    __table_args__ = (
        CheckConstraint("price_minor >= 0", name="extra_price_not_negative"),
        CheckConstraint("minutes BETWEEN 0 AND 240", name="extra_minutes_range"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    service_id: Mapped[int] = mapped_column(
        ForeignKey("services.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    price_minor: Mapped[int] = mapped_column(BigInteger, default=0)
    minutes: Mapped[int] = mapped_column(default=0)
    is_active: Mapped[bool] = mapped_column(default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class PriceRule(Base):
    """A different price at some times: a percentage up or down for bookings that start on these
    weekdays between `starts` and `ends`, local time (e.g. 20 % off on Tuesday mornings)."""

    __tablename__ = "price_rules"
    __table_args__ = (
        CheckConstraint("percent BETWEEN -90 AND 200 AND percent <> 0", name="rule_percent_range"),
        CheckConstraint("starts < ends", name="rule_starts_before_ends"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    # Only this service; None is every service.
    service_id: Mapped[int | None] = mapped_column(
        ForeignKey("services.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    # Monday is 0.
    weekdays: Mapped[list[int]] = mapped_column(ARRAY(Integer))
    starts: Mapped[time] = mapped_column(Time)
    ends: Mapped[time] = mapped_column(Time)
    percent: Mapped[int] = mapped_column()
    is_active: Mapped[bool] = mapped_column(default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class CounterMethod(StrEnum):
    CASH = "cash"
    TRANSFER = "transfer"
    CARD = "card"
    OTHER = "other"


class CounterPayment(Base):
    """Money taken at the business for a booking (the rest of the price, or all of it), with how
    it was paid and any tip. The day's cash report adds them up."""

    __tablename__ = "counter_payments"
    __table_args__ = (
        CheckConstraint(
            "amount_minor >= 0 AND tip_minor >= 0", name="counter_amounts_not_negative"
        ),
        CheckConstraint("amount_minor + tip_minor > 0", name="counter_something_paid"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    booking_id: Mapped[int] = mapped_column(
        ForeignKey("bookings.id", ondelete="CASCADE"), index=True
    )
    # Who gave the service, for the cash report by professional.
    resource_id: Mapped[int] = mapped_column(ForeignKey("resources.id", ondelete="CASCADE"))
    method: Mapped[CounterMethod] = mapped_column(_enum(CounterMethod, 10))
    amount_minor: Mapped[int] = mapped_column(BigInteger)
    tip_minor: Mapped[int] = mapped_column(BigInteger, default=0)
    note: Mapped[str] = mapped_column(String(200), default="")
    # The tip goes half to this other professional too; null is all to the one who served.
    tip_split_resource_id: Mapped[int | None] = mapped_column(
        ForeignKey("resources.id", ondelete="SET NULL")
    )
    taken_by: Mapped[int | None] = mapped_column(ForeignKey("users.id", ondelete="SET NULL"))
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), index=True
    )


class Product(Base):
    """Something the business sells at the counter (shampoo, a drink, grip tape), with its stock
    when it keeps count."""

    __tablename__ = "products"
    __table_args__ = (
        CheckConstraint("price_minor >= 0", name="product_price_not_negative"),
        CheckConstraint("stock IS NULL OR stock >= 0", name="product_stock_not_negative"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    price_minor: Mapped[int] = mapped_column(BigInteger)
    # None: the business doesn't keep count.
    stock: Mapped[int | None] = mapped_column()
    # What one costs the business, for the margin in reports; 0 is unknown.
    cost_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    # With stock counted: at that many or fewer the panel warns it's running out; 0 never.
    low_stock_at: Mapped[int] = mapped_column(default=3, server_default="3")
    # The business's own code for it (a SKU, a barcode), to find it fast; empty is none.
    code: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # A group for the reports and the cash register (hair care, drinks); empty is none.
    category: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # Who the business buys it from; empty is none.
    supplier: Mapped[str] = mapped_column(String(80), default="", server_default="")
    # The supplier's phone, to order by WhatsApp; empty is none.
    supplier_phone: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # Customers can ask for it when booking, to pick it up and pay at the visit.
    online: Mapped[bool] = mapped_column(default=False, server_default="false")
    is_active: Mapped[bool] = mapped_column(default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class ProductSale(Base):
    """Products sold at the counter, alone or with a booking, and how they were paid."""

    __tablename__ = "product_sales"
    __table_args__ = (
        CheckConstraint("quantity > 0", name="sale_quantity_positive"),
        CheckConstraint("unit_price_minor >= 0", name="sale_price_not_negative"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    product_id: Mapped[int] = mapped_column(ForeignKey("products.id", ondelete="CASCADE"))
    booking_id: Mapped[int | None] = mapped_column(ForeignKey("bookings.id", ondelete="SET NULL"))
    quantity: Mapped[int] = mapped_column()
    # The price when it was sold, so a later change doesn't rewrite the day's cash.
    unit_price_minor: Mapped[int] = mapped_column(BigInteger)
    method: Mapped[CounterMethod] = mapped_column(_enum(CounterMethod, 10))
    taken_by: Mapped[int | None] = mapped_column(ForeignKey("users.id", ondelete="SET NULL"))
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), index=True
    )


class Expense(Base):
    """Money the business spent on a local date (rent, supplies, a supplier), so the day's and the
    month's results can show what's left."""

    __tablename__ = "expenses"
    __table_args__ = (CheckConstraint("amount_minor > 0", name="expense_amount_positive"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    day: Mapped[date] = mapped_column(Date, index=True)
    category: Mapped[str] = mapped_column(String(40))
    description: Mapped[str] = mapped_column(String(200), default="")
    amount_minor: Mapped[int] = mapped_column(BigInteger)
    method: Mapped[CounterMethod] = mapped_column(_enum(CounterMethod, 10))
    # Comes back every month (rent, a subscription), so it can be copied to the next one.
    fixed: Mapped[bool] = mapped_column(default=False, server_default="false")
    created_by: Mapped[int | None] = mapped_column(ForeignKey("users.id", ondelete="SET NULL"))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class CashCount(Base):
    """The cash counted in the drawer at the end of a local day, with the change it started with,
    so the difference with what should be there shows."""

    __tablename__ = "cash_counts"
    __table_args__ = (
        UniqueConstraint("business_id", "day"),
        CheckConstraint("opening_minor >= 0 AND counted_minor >= 0", name="cash_count_positive"),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    day: Mapped[date] = mapped_column(Date)
    opening_minor: Mapped[int] = mapped_column(BigInteger, default=0)
    counted_minor: Mapped[int] = mapped_column(BigInteger)
    note: Mapped[str] = mapped_column(String(200), default="")
    counted_by: Mapped[int | None] = mapped_column(ForeignKey("users.id", ondelete="SET NULL"))
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), onupdate=func.now()
    )


class ActivityAction(StrEnum):
    BOOKING_CREATED = "booking_created"
    SERIES_CREATED = "series_created"
    SERIES_CANCELLED = "series_cancelled"
    STATUS_CHANGED = "status_changed"
    BOOKING_MOVED = "booking_moved"
    STAFF_NOTE = "staff_note"
    PAYMENT_TAKEN = "payment_taken"
    PAYMENT_UNDONE = "payment_undone"


class ActivityEntry(Base):
    """Something someone in the team did in the panel, so the owner can see who did what."""

    __tablename__ = "activity"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    user_id: Mapped[int | None] = mapped_column(ForeignKey("users.id", ondelete="SET NULL"))
    booking_id: Mapped[int | None] = mapped_column(ForeignKey("bookings.id", ondelete="SET NULL"))
    action: Mapped[ActivityAction] = mapped_column(_enum(ActivityAction, 20))
    # The new status for a status change.
    status: Mapped[str] = mapped_column(String(20), default="", server_default="")
    # The money for a payment; how many bookings for a series.
    amount_minor: Mapped[int | None] = mapped_column(BigInteger)
    # The new start for a move.
    moved_to: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), index=True)


class PhotoKind(StrEnum):
    # A reference the customer attached when booking.
    REFERENCE = "reference"
    # A picture of the deposit's bank transfer.
    TRANSFER = "transfer"
    # The team's pictures of the visit, which the customer sees on their booking.
    BEFORE = "before"
    AFTER = "after"


class BookingPhoto(Base):
    """A picture the customer attached to a booking, kept in the database (at most 2 MB)."""

    __tablename__ = "booking_photos"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    booking_id: Mapped[int] = mapped_column(
        ForeignKey("bookings.id", ondelete="CASCADE"), index=True
    )
    kind: Mapped[PhotoKind] = mapped_column(_enum(PhotoKind, 10))
    content_type: Mapped[str] = mapped_column(String(40))
    data: Mapped[bytes] = mapped_column(LargeBinary)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class TimeClock(Base):
    """When someone of the team started and ended a shift; `out_at` null is still working."""

    __tablename__ = "time_clock"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    user_id: Mapped[int] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    in_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    out_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))


class PriceQuote(Base):
    """A quote the business sends a customer: services with their prices, and a link that shows
    it and books them."""

    __tablename__ = "price_quotes"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    code: Mapped[str] = mapped_column(String(20), unique=True)
    customer_name: Mapped[str] = mapped_column(String(120))
    phone: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # [{"service_id": 1 or null, "name": ..., "price_minor": ...}]
    items: Mapped[list[dict[str, object]]] = mapped_column(JSONB, default=list)
    note: Mapped[str] = mapped_column(String(500), default="", server_default="")
    valid_until: Mapped[date | None] = mapped_column(Date)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class PageView(Base):
    """How many times the booking page opened on a local day."""

    __tablename__ = "page_views"

    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), primary_key=True
    )
    day: Mapped[date] = mapped_column(Date, primary_key=True)
    views: Mapped[int] = mapped_column(default=0)


class QueueStatus(StrEnum):
    WAITING = "waiting"
    CALLED = "called"
    DONE = "done"
    LEFT = "left"


class QueueEntry(Base):
    """Someone who came without a booking and waits their turn in the business's line."""

    __tablename__ = "queue_entries"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(120))
    phone: Mapped[str] = mapped_column(String(40), default="", server_default="")
    token_hash: Mapped[str] = mapped_column(String(64), unique=True)
    status: Mapped[QueueStatus] = mapped_column(_enum(QueueStatus, 10), default=QueueStatus.WAITING)
    called_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # Attended first: older people, pregnant women, people with a disability.
    preferential: Mapped[bool] = mapped_column(default=False, server_default="false")
    # Their number for the day (A-12), shown on their phone and the screen.
    number: Mapped[int] = mapped_column(default=0, server_default="0")
    # The team moved them up or down: lower goes first; 0 keeps the order they came.
    sort_key: Mapped[int] = mapped_column(default=0, server_default="0")
    # Whether the "one person ahead" message went (simulated).
    next_notice_sent: Mapped[bool] = mapped_column(default=False, server_default="false")
    customer_id: Mapped[int | None] = mapped_column(ForeignKey("customers.id", ondelete="SET NULL"))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class StaffMessage(Base):
    """A message to someone of the team or to the business itself, in the outbox. Like the
    customers' ones it counts as sent (simulated): no provider is connected yet."""

    __tablename__ = "staff_messages"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    # "new_booking", "same_day", "tomorrow", "new_device".
    kind: Mapped[str] = mapped_column(String(20))
    to: Mapped[str] = mapped_column(String(254))
    body: Mapped[str] = mapped_column(String(2000))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class ChargeKind(StrEnum):
    LATE_CANCEL = "late_cancel"
    NO_SHOW = "no_show"


class CustomerCharge(Base):
    """A fee for cancelling late or not coming, kept as the customer's debt until it's paid at
    the counter or the team waives it (simulated: no card is charged)."""

    __tablename__ = "customer_charges"
    __table_args__ = (CheckConstraint("amount_minor > 0", name="charge_amount_positive"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(
        ForeignKey("customers.id", ondelete="CASCADE"), index=True
    )
    booking_id: Mapped[int | None] = mapped_column(
        ForeignKey("bookings.id", ondelete="SET NULL"), unique=True
    )
    resource_id: Mapped[int | None] = mapped_column(ForeignKey("resources.id", ondelete="SET NULL"))
    kind: Mapped[ChargeKind] = mapped_column(_enum(ChargeKind, 12))
    amount_minor: Mapped[int] = mapped_column(BigInteger)
    # The professional's part of it.
    staff_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    paid_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    waived_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class MembershipPlan(Base):
    """A monthly plan customers join: a percent off every booking and bookings included."""

    __tablename__ = "membership_plans"
    __table_args__ = (
        CheckConstraint("price_minor >= 0", name="plan_price_not_negative"),
        CheckConstraint(
            "discount_percent BETWEEN 0 AND 100", name="plan_discount_between_0_and_100"
        ),
    )

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    description: Mapped[str] = mapped_column(String(300), default="", server_default="")
    price_minor: Mapped[int] = mapped_column(BigInteger)
    discount_percent: Mapped[int] = mapped_column(default=0, server_default="0")
    # Bookings a month that cost nothing; 0 is none.
    included_per_month: Mapped[int] = mapped_column(default=0, server_default="0")
    # Customers can join it from the booking page (simulated payment).
    online: Mapped[bool] = mapped_column(default=False, server_default="false")
    is_active: Mapped[bool] = mapped_column(default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class Membership(Base):
    """A customer's plan: active from `started_on` and renewed every month on `renews_on`."""

    __tablename__ = "memberships"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(
        ForeignKey("customers.id", ondelete="CASCADE"), index=True
    )
    plan_id: Mapped[int] = mapped_column(ForeignKey("membership_plans.id", ondelete="CASCADE"))
    started_on: Mapped[date] = mapped_column(Date)
    renews_on: Mapped[date] = mapped_column(Date)
    paused_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    ended_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    # Whether the "renews in 3 days" message went for the current `renews_on` (simulated).
    notice_for: Mapped[date | None] = mapped_column(Date)
    # A second person who shares it (a couple, a family): same discount and visits.
    partner_customer_id: Mapped[int | None] = mapped_column(
        ForeignKey("customers.id", ondelete="SET NULL")
    )
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class OtherIncome(Base):
    """Money taken at the counter that isn't for a booking: a debt paid, a membership."""

    __tablename__ = "other_income"
    __table_args__ = (CheckConstraint("amount_minor > 0", name="other_income_positive"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int | None] = mapped_column(ForeignKey("customers.id", ondelete="SET NULL"))
    # "charge" or "membership".
    kind: Mapped[str] = mapped_column(String(12))
    amount_minor: Mapped[int] = mapped_column(BigInteger)
    method: Mapped[CounterMethod] = mapped_column(_enum(CounterMethod, 10))
    note: Mapped[str] = mapped_column(String(200), default="", server_default="")
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), index=True
    )


class ServiceSupply(Base):
    """A product a service uses up each time (a dye, a mask), taken from the stock when the
    visit is done and counted in the service's cost."""

    __tablename__ = "service_supplies"
    __table_args__ = (CheckConstraint("quantity > 0", name="supply_quantity_positive"),)

    service_id: Mapped[int] = mapped_column(
        ForeignKey("services.id", ondelete="CASCADE"), primary_key=True
    )
    product_id: Mapped[int] = mapped_column(
        ForeignKey("products.id", ondelete="CASCADE"), primary_key=True
    )
    quantity: Mapped[int] = mapped_column(default=1)


class CustomerFormula(Base):
    """A formula or recipe used on a customer (a color, a mix), dated, for the next visit."""

    __tablename__ = "customer_formulas"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(
        ForeignKey("customers.id", ondelete="CASCADE"), index=True
    )
    text: Mapped[str] = mapped_column(String(500))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class CustomerFile(Base):
    """A picture or a document on a customer's card (a before and after, a form), kept in the
    database (at most 2 MB)."""

    __tablename__ = "customer_files"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(
        ForeignKey("customers.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(120))
    content_type: Mapped[str] = mapped_column(String(80))
    data: Mapped[bytes] = mapped_column(LargeBinary)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class OneTimeLink(Base):
    """A booking link that works once: the business sends it to one person."""

    __tablename__ = "one_time_links"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    code: Mapped[str] = mapped_column(String(16), unique=True)
    label: Mapped[str] = mapped_column(String(80), default="", server_default="")
    service_id: Mapped[int | None] = mapped_column(ForeignKey("services.id", ondelete="CASCADE"))
    used_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    booking_id: Mapped[int | None] = mapped_column(ForeignKey("bookings.id", ondelete="SET NULL"))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class CustomerServicePref(Base):
    """A service's own length or price for one customer (they take longer, or a price agreed)."""

    __tablename__ = "customer_service_prefs"
    __table_args__ = (UniqueConstraint("customer_id", "service_id"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(ForeignKey("customers.id", ondelete="CASCADE"))
    service_id: Mapped[int] = mapped_column(ForeignKey("services.id", ondelete="CASCADE"))
    duration_minutes: Mapped[int | None] = mapped_column(SmallInteger)
    price_minor: Mapped[int | None] = mapped_column(BigInteger)
    note: Mapped[str] = mapped_column(String(200), default="", server_default="")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class TimePoll(Base):
    """A vote on a few times (a workshop, a group class): people say which suit them."""

    __tablename__ = "time_polls"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    code: Mapped[str] = mapped_column(String(16), unique=True)
    title: Mapped[str] = mapped_column(String(120))
    note: Mapped[str] = mapped_column(String(500), default="", server_default="")
    # [{"starts_at": iso, "minutes": int, "cap": int}], 2 to 10.
    options: Mapped[list[dict[str, object]]] = mapped_column(JSONB, default=list)
    closes_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    chosen: Mapped[int | None] = mapped_column(SmallInteger)
    closed_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    resource_id: Mapped[int | None] = mapped_column(ForeignKey("resources.id", ondelete="SET NULL"))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class PollVote(Base):
    __tablename__ = "poll_votes"

    id: Mapped[int] = mapped_column(primary_key=True)
    poll_id: Mapped[int] = mapped_column(
        ForeignKey("time_polls.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int | None] = mapped_column(ForeignKey("customers.id", ondelete="SET NULL"))
    name: Mapped[str] = mapped_column(String(120))
    phone: Mapped[str] = mapped_column(String(32), default="", server_default="")
    # [{"i": option index, "maybe": bool}]
    picks: Mapped[list[dict[str, object]]] = mapped_column(JSONB, default=list)
    none_fit: Mapped[bool] = mapped_column(default=False, server_default="false")
    comment: Mapped[str] = mapped_column(String(300), default="", server_default="")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class PurchaseOrder(Base):
    """What the business asks a supplier for; received, it adds to the stock."""

    __tablename__ = "purchase_orders"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    supplier: Mapped[str] = mapped_column(String(120), default="", server_default="")
    supplier_phone: Mapped[str] = mapped_column(String(32), default="", server_default="")
    note: Mapped[str] = mapped_column(String(300), default="", server_default="")
    # [{"product_id": int, "quantity": int, "cost_minor": int | None}]
    lines: Mapped[list[dict[str, object]]] = mapped_column(JSONB, default=list)
    sent_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    received_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class StockMove(Base):
    """Every change to a product's stock and why: a sale, a purchase, a loss, a count."""

    __tablename__ = "stock_moves"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    product_id: Mapped[int] = mapped_column(
        ForeignKey("products.id", ondelete="CASCADE"), index=True
    )
    change: Mapped[int] = mapped_column(Integer)
    # sale, purchase, loss, breakage, internal, count, other
    reason: Mapped[str] = mapped_column(String(16))
    note: Mapped[str] = mapped_column(String(200), default="", server_default="")
    cost_minor: Mapped[int] = mapped_column(BigInteger, default=0, server_default="0")
    by: Mapped[str] = mapped_column(String(120), default="", server_default="")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class SavedSegment(Base):
    """A group of customers kept by name to send campaigns to again."""

    __tablename__ = "saved_segments"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    tag: Mapped[str] = mapped_column(String(40), default="", server_default="")
    inactive_days: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class CampaignTemplate(Base):
    __tablename__ = "campaign_templates"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    body: Mapped[str] = mapped_column(String(1000))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class PayLink(Base):
    """A payment link that isn't for a booking (a product, a workshop, a debt), simulated."""

    __tablename__ = "pay_links"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    code: Mapped[str] = mapped_column(String(16), unique=True)
    concept: Mapped[str] = mapped_column(String(120))
    amount_minor: Mapped[int] = mapped_column(BigInteger)
    customer_id: Mapped[int | None] = mapped_column(ForeignKey("customers.id", ondelete="SET NULL"))
    expires_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    paid_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    paid_by: Mapped[str] = mapped_column(String(120), default="", server_default="")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class ChecklistItem(Base):
    """Something to check every day when opening or closing the place."""

    __tablename__ = "checklist_items"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    text: Mapped[str] = mapped_column(String(120))
    # "open" or "close"
    part: Mapped[str] = mapped_column(String(8), default="open", server_default="open")
    sort_order: Mapped[int] = mapped_column(SmallInteger, default=0, server_default="0")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class ChecklistTick(Base):
    __tablename__ = "checklist_ticks"
    __table_args__ = (UniqueConstraint("item_id", "day"),)

    id: Mapped[int] = mapped_column(primary_key=True)
    item_id: Mapped[int] = mapped_column(
        ForeignKey("checklist_items.id", ondelete="CASCADE"), index=True
    )
    day: Mapped[date] = mapped_column(Date)
    by: Mapped[str] = mapped_column(String(120), default="", server_default="")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class Location(Base):
    """A branch of the business: its own address, where some professionals work."""

    __tablename__ = "locations"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    address: Mapped[str] = mapped_column(String(200), default="", server_default="")
    phone: Mapped[str] = mapped_column(String(40), default="", server_default="")
    # Shown on the page and in the messages ("Entrada por el costado").
    note: Mapped[str] = mapped_column(String(200), default="", server_default="")
    sort_order: Mapped[int] = mapped_column(default=0, server_default="0")
    is_active: Mapped[bool] = mapped_column(default=True, server_default="true")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class PointEntry(Base):
    """A change to a customer's points: earned at a visit, used, given by hand or expired."""

    __tablename__ = "point_entries"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(
        ForeignKey("customers.id", ondelete="CASCADE"), index=True
    )
    booking_id: Mapped[int | None] = mapped_column(ForeignKey("bookings.id", ondelete="SET NULL"))
    change: Mapped[int] = mapped_column()
    # visit, online, birthday, referral, redeem, adjust, expire, undo.
    reason: Mapped[str] = mapped_column(String(20))
    note: Mapped[str] = mapped_column(String(200), default="", server_default="")
    by: Mapped[str] = mapped_column(String(120), default="", server_default="")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class ApiKey(Base):
    """A key another program uses to read the business's data; only its hash is kept."""

    __tablename__ = "api_keys"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    prefix: Mapped[str] = mapped_column(String(12))
    key_hash: Mapped[str] = mapped_column(String(64), unique=True)
    last_used_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    revoked_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class Webhook(Base):
    """An address told about bookings as they happen (simulated: the deliveries are logged)."""

    __tablename__ = "webhooks"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    url: Mapped[str] = mapped_column(String(300))
    events: Mapped[list[str]] = mapped_column(JSONB, default=list, server_default="[]")
    secret: Mapped[str] = mapped_column(String(64))
    is_active: Mapped[bool] = mapped_column(default=True, server_default="true")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class WebhookDelivery(Base):
    """One event that would have gone to a webhook, with its body and signature."""

    __tablename__ = "webhook_deliveries"

    id: Mapped[int] = mapped_column(primary_key=True)
    webhook_id: Mapped[int] = mapped_column(
        ForeignKey("webhooks.id", ondelete="CASCADE"), index=True
    )
    event: Mapped[str] = mapped_column(String(40))
    payload: Mapped[dict[str, object]] = mapped_column(JSONB)
    signature: Mapped[str] = mapped_column(String(80))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class PortalCode(Base):
    """A code sent to a customer's phone (simulated) to open their page; only its hash is kept."""

    __tablename__ = "portal_codes"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(ForeignKey("customers.id", ondelete="CASCADE"))
    code_hash: Mapped[str] = mapped_column(String(64))
    tries: Mapped[int] = mapped_column(default=0, server_default="0")
    expires_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    used_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class PortalSession(Base):
    """A customer signed in to their page; the token's hash is kept, for a day."""

    __tablename__ = "portal_sessions"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(ForeignKey("customers.id", ondelete="CASCADE"))
    token_hash: Mapped[str] = mapped_column(String(64), unique=True)
    expires_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class Automation(Base):
    """A rule the business sets: when something happens to a booking, send a message (simulated),
    add a tag or give points, some hours later."""

    __tablename__ = "automations"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    # booking.created, booking.completed, booking.no_show, booking.cancelled or first_visit.
    trigger: Mapped[str] = mapped_column(String(30))
    service_id: Mapped[int | None] = mapped_column(
        ForeignKey("services.id", ondelete="CASCADE"), index=True
    )
    delay_hours: Mapped[int] = mapped_column(default=0, server_default="0")
    message: Mapped[str] = mapped_column(String(500), default="", server_default="")
    add_tag: Mapped[str] = mapped_column(String(30), default="", server_default="")
    give_points: Mapped[int] = mapped_column(default=0, server_default="0")
    is_active: Mapped[bool] = mapped_column(default=True, server_default="true")
    runs: Mapped[int] = mapped_column(default=0, server_default="0")
    last_run_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class IntakeForm(Base):
    """A consultation form the customer fills before some services, once or every some days."""

    __tablename__ = "intake_forms"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    name: Mapped[str] = mapped_column(String(80))
    intro: Mapped[str] = mapped_column(String(500), default="", server_default="")
    # [{label, kind, options, required}] like a service's questions.
    fields: Mapped[list[dict[str, Any]]] = mapped_column(JSONB, default=list, server_default="[]")
    service_ids: Mapped[list[int]] = mapped_column(JSONB, default=list, server_default="[]")
    # 0 asks only once; otherwise again after that many days.
    every_days: Mapped[int] = mapped_column(default=0, server_default="0")
    # The customer types their name to say the answers are true.
    ask_name: Mapped[bool] = mapped_column(default=False, server_default="false")
    is_active: Mapped[bool] = mapped_column(default=True, server_default="true")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class FormRequest(Base):
    """A form sent to a customer for a booking, with its link and, once filled, the answers."""

    __tablename__ = "form_requests"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    form_id: Mapped[int] = mapped_column(
        ForeignKey("intake_forms.id", ondelete="CASCADE"), index=True
    )
    customer_id: Mapped[int] = mapped_column(
        ForeignKey("customers.id", ondelete="CASCADE"), index=True
    )
    booking_id: Mapped[int | None] = mapped_column(
        ForeignKey("bookings.id", ondelete="SET NULL"), index=True
    )
    token: Mapped[str] = mapped_column(String(40), unique=True)
    answers: Mapped[list[dict[str, Any]]] = mapped_column(JSONB, default=list, server_default="[]")
    signed_name: Mapped[str] = mapped_column(String(120), default="", server_default="")
    done_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())


class PriceSchedule(Base):
    """A raise (or cut) of prices the business set for a day; it applies by itself then."""

    __tablename__ = "price_schedules"

    id: Mapped[int] = mapped_column(primary_key=True)
    business_id: Mapped[int] = mapped_column(
        ForeignKey("businesses.id", ondelete="CASCADE"), index=True
    )
    percent: Mapped[float] = mapped_column()
    category: Mapped[str] = mapped_column(String(60), default="", server_default="")
    round_to: Mapped[int] = mapped_column(default=1, server_default="1")
    include_professionals: Mapped[bool] = mapped_column(default=True, server_default="true")
    apply_on: Mapped[date] = mapped_column()
    applied_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), server_default=func.now())
