"""Request and response bodies. Amounts are integers in minor units of the business's currency;
datetimes are ISO 8601 with their offset."""

import re
from datetime import date, datetime, time
from itertools import pairwise
from typing import Annotated, Any, Literal
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

from pydantic import (
    AfterValidator,
    AwareDatetime,
    BaseModel,
    ConfigDict,
    EmailStr,
    Field,
    StringConstraints,
    computed_field,
    model_validator,
)

from app.models import (
    BookingSource,
    BookingStatus,
    CancelledBy,
    CounterMethod,
    CouponKind,
    DepositKind,
    NoShowRule,
    Role,
)


class ErrorRead(BaseModel):
    detail: str


class HealthRead(BaseModel):
    status: str


def _lower(value: str) -> str:
    return value.strip().lower()


Email = Annotated[EmailStr, AfterValidator(_lower)]
SEATS = Annotated[int, Field(ge=1, le=50)]
Code = Annotated[str, StringConstraints(strip_whitespace=True, min_length=3, max_length=30)]
Name = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]
ShortName = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=80)]
# One short line, like an item of what a service includes.
ShortText = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=80)]
Slug = Annotated[str, StringConstraints(pattern=r"^[a-z0-9](?:[a-z0-9-]{1,38}[a-z0-9])$")]
Currency = Annotated[str, StringConstraints(pattern=r"^[A-Z]{3}$")]
Password = Annotated[str, StringConstraints(min_length=10, max_length=200)]


def _time_zone(value: str) -> str:
    try:
        ZoneInfo(value)
    except ZoneInfoNotFoundError, ValueError:
        raise ValueError("unknown time zone") from None
    return value


TimeZone = Annotated[str, AfterValidator(_time_zone)]


def _phone(value: str) -> str:
    """Digits only, with a leading + kept, so one person is one customer however they type it."""
    digits = re.sub(r"\D", "", value)
    if not 6 <= len(digits) <= 20:
        raise ValueError("invalid phone")
    return ("+" if value.strip().startswith("+") else "") + digits


Phone = Annotated[str, AfterValidator(_phone)]
# How a customer heard of the business, when its page asks.
HeardFrom = Literal["", "instagram", "google", "friend", "walked_by", "other"]
# An https address, or empty for none.
HttpsUrl = Annotated[
    str, StringConstraints(strip_whitespace=True, max_length=300, pattern=r"^(https://\S+)?$")
]


# Auth


class SignupCreate(BaseModel):
    """A new business and its owner."""

    business_name: ShortName
    # The public page's address; made from the name when missing.
    slug: Slug | None = None
    timezone: TimeZone = "America/Argentina/Buenos_Aires"
    currency: Currency = "ARS"
    full_name: Name
    email: Email
    password: Password


class LoginCreate(BaseModel):
    email: Email
    password: str


class PasswordChange(BaseModel):
    current_password: Annotated[str, StringConstraints(max_length=200)]
    new_password: Password


class SessionRead(BaseModel):
    id: int
    created_at: datetime
    expires_at: datetime
    device: str
    current: bool


class SessionsClosed(BaseModel):
    closed: int


class UserRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    business_id: int
    email: str
    full_name: str
    role: Role
    # Their own resource (agenda), when the owner linked one.
    resource_id: int | None = None


class TokenRead(BaseModel):
    access_token: str
    token_type: Literal["bearer"] = "bearer"
    expires_at: datetime
    user: UserRead


# Business


Text = Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)]
Short = Annotated[str, StringConstraints(strip_whitespace=True, max_length=60)]


class FaqItem(BaseModel):
    question: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=200)]
    answer: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=1000)]


class FinderAnswer(BaseModel):
    """One answer of the "help me choose" guide and the services it points to."""

    label: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=60)]
    service_ids: Annotated[list[int], Field(min_length=1, max_length=50)]


class FinderStep(BaseModel):
    question: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]
    answers: Annotated[list[FinderAnswer], Field(min_length=2, max_length=6)]


# What a review can say the customer liked most.
Praise = Literal["puntual", "atencion", "limpieza", "resultado", "precio", "ambiente"]


# The amenities a place can show on its page.
Amenity = Literal[
    "wifi", "parking", "accessible", "air", "card", "pets", "kids", "coffee", "shower", "lockers"
]


class PostItem(BaseModel):
    """A piece of news on the booking page."""

    title: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=80)]
    body: Annotated[str, StringConstraints(strip_whitespace=True, max_length=600)] = ""
    date: date


class ShortcutItem(BaseModel):
    """A button at the top of the page that shows only some services."""

    label: ShortText
    service_ids: Annotated[list[int], Field(min_length=1, max_length=20)]


class ZoneItem(BaseModel):
    """Where a service at the customer's place goes, with what it adds to the price."""

    name: ShortText
    surcharge_minor: int = Field(default=0, ge=0)


ClockText = Annotated[str, StringConstraints(pattern=r"^([01][0-9]|2[0-3]):[0-5][0-9]$")]


class VariantItem(BaseModel):
    """A version of a service to choose, adding minutes and price to the service's."""

    name: ShortText
    minutes: int = Field(default=0, ge=0, le=480)
    price_minor: int = Field(default=0, ge=0)


class BusinessRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    slug: str
    description: str
    address: str
    phone: str
    whatsapp: str
    instagram: str
    requires_approval: bool
    reminder_hours: int
    timezone: str
    currency: str
    slot_step_minutes: int
    min_notice_minutes: int
    max_days_ahead: int
    deposit_hold_minutes: int
    cancel_until_hours: int
    loyalty_visits: int
    loyalty_reward: str
    allow_full_payment: bool = False
    no_show_limit: int = 0
    no_show_rule: NoShowRule = NoShowRule.DEPOSIT
    max_active_bookings: int = 0
    booking_policy: str = ""
    announcement: str = ""
    thanks_message: str = ""
    monthly_goal_minor: int = 0
    online_paused: bool = False
    online_paused_until: date | None = None
    birthday_greeting: bool = False
    birthday_message: str = ""
    brand_color: str = ""
    faq: list[FaqItem] = []
    quick_replies: list[str] = []
    website: str = ""
    facebook: str = ""
    tiktok: str = ""
    accepted_methods: list[CounterMethod] = []
    second_reminder_hours: int = 0
    booked_message: str = ""
    privacy_policy: str = ""
    reminder_message: str = ""
    same_day_until: time | None = None
    max_moves: int = 0
    require_email: bool = False
    ask_birthday: bool = False
    ask_heard_from: bool = False
    tax_id: str = ""
    cover_url: str = ""
    cancelled_message: str = ""
    note_templates: list[str] = []
    welcome_message: str = ""
    refund_until_hours: int = 0
    door_check_in: bool = False
    one_per_day: bool = False
    frequent_visits: int = 0
    daily_online_limit: int = 0
    review_delay_hours: int = 0
    expense_budget_minor: int = 0
    booking_code: str = ""
    ask_insurance: bool = False
    ask_document: bool = False
    last_minute_hours: int = 0
    last_minute_percent: int = 0
    monthly_limit: int = 0
    gallery: list[str] = []
    no_slots_message: str = ""
    google_review_url: str = ""
    hide_resource_choice: bool = False
    cancel_reason_required: bool = False
    late_cancels_count: bool = False
    full_payment_discount_percent: int = 0
    late_tolerance_minutes: int = 0
    ask_invoice: bool = False
    ask_emergency: bool = False
    message_signature: str = ""
    quiet_from: int = 0
    quiet_until: int = 0
    referral_percent: int = 0
    auto_complete: bool = False
    tax_percent: float = 0
    transfer_info: str = ""
    trusted_skip_approval: bool = False
    success_message: str = ""
    show_reviews: bool = True
    show_team: bool = True
    quick_notes: list[str] = []
    show_count: bool = False
    show_packages: bool = False
    first_visit_percent: int = 0
    max_parallel: int = 0
    hide_address: bool = False
    weekly_limit: int = 0
    auto_tag: str = ""
    auto_tag_visits: int = 0
    returning_skip_approval: bool = False
    map_in_reminder: bool = False
    approval_expiry_hours: int = 0
    birthday_percent: int = 0
    tip_percents: list[int] = []
    cancel_reasons: list[str] = []
    compact_slots: bool = False
    look_busy_percent: int = 0
    balance_team: bool = False
    amenities: list[str] = []
    posts: list[PostItem] = []
    shortcuts: list[ShortcutItem] = []
    zones: list[ZoneItem] = []
    gift_card_amounts: list[int] = []
    sell_packages: bool = False
    listed: bool = False
    kind: str = ""
    city: str = ""
    same_day_alert: bool = False
    idle_logout_minutes: int = 0
    customer_fields: list[str] = []
    queue_enabled: bool = False
    early_percent: int = 0
    early_days: int = 0
    refund_as_credit: bool = False
    open_matches: bool = False
    queue_max: int = 0
    queue_until: str = ""
    queue_closed_on: date | None = None
    queue_tolerance_minutes: int = 0
    queue_minutes_each: int = 20
    walk_in_weekdays: list[int] = []
    late_cancel_hours: int = 0
    late_cancel_fee_minor: int = 0
    no_show_fee_minor: int = 0
    fee_staff_percent: int = 0
    daily_summary: bool = False
    weekly_summary: bool = False
    auto_fixed_expenses: bool = False
    block_with_debt: bool = False
    no_show_deposit_percent: int = 0
    no_show_deposit_cap_percent: int = 100
    unconfirmed_release_hours: int = 0
    new_customers_daily: int = 0
    new_customer_notice_hours: int = 0
    forgive_first_late_cancel: bool = False
    pencil_hours: int = 24
    overbook_daily: int = 0
    tier_silver_minor: int = 0
    tier_gold_minor: int = 0
    tier_silver_percent: int = 0
    tier_gold_percent: int = 0
    ask_nps: bool = False
    winback_days: int = 0
    winback_percent: int = 0
    expense_budgets: dict[str, int] = {}
    away_message: str = ""
    points_per_thousand: int = 0
    points_online_bonus: int = 0
    points_birthday_bonus: int = 0
    points_referral_bonus: int = 0
    point_value_minor: int = 0
    points_min_redeem: int = 0
    points_expire_days: int = 0
    referral_reward_minor: int = 0
    referral_min_minor: int = 0
    customer_portal: bool = False
    embed_label: str = ""
    embed_color: str = ""
    finder: list[FinderStep] = []


class BusinessUpdate(BaseModel):
    name: ShortName | None = None
    slug: Slug | None = None
    description: Text | None = None
    address: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] | None = None
    phone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=32)] | None = None
    whatsapp: Annotated[str, StringConstraints(strip_whitespace=True, max_length=32)] | None = None
    instagram: Short | None = None
    requires_approval: bool | None = None
    reminder_hours: int | None = Field(default=None, ge=0, le=24 * 7)
    timezone: TimeZone | None = None
    slot_step_minutes: int | None = Field(default=None, ge=5, le=240)
    min_notice_minutes: int | None = Field(default=None, ge=0, le=60 * 24 * 30)
    max_days_ahead: int | None = Field(default=None, ge=1, le=365)
    deposit_hold_minutes: int | None = Field(default=None, ge=5, le=60 * 24)
    cancel_until_hours: int | None = Field(default=None, ge=0, le=24 * 30)
    # Every that many visits earn the reward; 0 turns the loyalty card off.
    loyalty_visits: int | None = Field(default=None, ge=0, le=100)
    loyalty_reward: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] | None
    ) = None
    allow_full_payment: bool | None = None
    # After that many no-shows the rule applies to online bookings; 0 turns it off.
    no_show_limit: int | None = Field(default=None, ge=0, le=20)
    no_show_rule: NoShowRule | None = None
    # At most that many upcoming bookings per customer online; 0 turns it off.
    max_active_bookings: int | None = Field(default=None, ge=0, le=50)
    # Customers accept it when booking online; empty asks nothing.
    booking_policy: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=1000)] | None
    ) = None
    # A notice at the top of the booking page; empty shows none.
    announcement: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    # The business's own words after a visit, in place of the default thanks; empty uses it.
    thanks_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    # What it aims to take in a month from attended bookings; 0 sets none.
    monthly_goal_minor: int | None = Field(default=None, ge=0, le=10**13)
    # Stops online bookings for a while (holidays, a full week); the app still books.
    online_paused: bool | None = None
    # With online_paused true: the pause's last day; left out, the pause has no end.
    online_paused_until: date | None = None
    birthday_greeting: bool | None = None
    # {nombre} becomes the customer's name; empty uses the default greeting.
    birthday_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    # #RRGGBB for its page; empty uses Turnos's own.
    brand_color: Annotated[str, StringConstraints(pattern=r"^(#[0-9A-Fa-f]{6})?$")] | None = None
    # Questions and answers for its page, in order; an empty list shows none.
    faq: list[FaqItem] | None = Field(default=None, max_length=15)
    # An https address; empty takes it off.
    website: (
        Annotated[
            str,
            StringConstraints(strip_whitespace=True, max_length=200, pattern=r"^(https://\S+)?$"),
        ]
        | None
    ) = None
    # The page's user name, without the address.
    facebook: (
        Annotated[
            str,
            StringConstraints(strip_whitespace=True, max_length=100, pattern=r"^[A-Za-z0-9._-]*$"),
        ]
        | None
    ) = None
    tiktok: (
        Annotated[
            str,
            StringConstraints(strip_whitespace=True, max_length=100, pattern=r"^@?[A-Za-z0-9._]*$"),
        ]
        | None
    ) = None
    accepted_methods: list[CounterMethod] | None = Field(default=None, max_length=4)
    second_reminder_hours: int | None = Field(default=None, ge=0, le=24 * 7)
    booked_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    privacy_policy: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=3000)] | None
    ) = None
    reminder_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    # Null keeps same-day bookings open all day.
    same_day_until: time | None = None
    max_moves: int | None = Field(default=None, ge=0, le=20)
    require_email: bool | None = None
    ask_birthday: bool | None = None
    ask_heard_from: bool | None = None
    tax_id: Annotated[str, StringConstraints(strip_whitespace=True, max_length=30)] | None = None
    cover_url: HttpsUrl | None = None
    cancelled_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    note_templates: (
        list[Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]]
        | None
    ) = Field(default=None, max_length=12)
    welcome_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    refund_until_hours: int | None = Field(default=None, ge=0, le=24 * 30)
    door_check_in: bool | None = None
    one_per_day: bool | None = None
    frequent_visits: int | None = Field(default=None, ge=0, le=500)
    daily_online_limit: int | None = Field(default=None, ge=0, le=1000)
    # Letters, digits and dashes; empty opens the page to everyone.
    booking_code: (
        Annotated[str, StringConstraints(strip_whitespace=True, pattern=r"^[A-Za-z0-9-]{0,30}$")]
        | None
    ) = None
    ask_insurance: bool | None = None
    ask_document: bool | None = None
    # Online bookings that start within the hours cost the percent less; 0 hours is off.
    last_minute_hours: int | None = Field(default=None, ge=0, le=72)
    last_minute_percent: int | None = Field(default=None, ge=0, le=90)
    monthly_limit: int | None = Field(default=None, ge=0, le=100)
    gallery: Annotated[list[HttpsUrl], Field(max_length=6)] | None = None
    no_slots_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    google_review_url: HttpsUrl | None = None
    hide_resource_choice: bool | None = None
    cancel_reason_required: bool | None = None
    late_cancels_count: bool | None = None
    full_payment_discount_percent: int | None = Field(default=None, ge=0, le=50)
    late_tolerance_minutes: int | None = Field(default=None, ge=0, le=120)
    ask_invoice: bool | None = None
    ask_emergency: bool | None = None
    message_signature: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=80)] | None
    ) = None
    quiet_from: int | None = Field(default=None, ge=0, le=23)
    quiet_until: int | None = Field(default=None, ge=0, le=23)
    referral_percent: int | None = Field(default=None, ge=0, le=100)
    auto_complete: bool | None = None
    tax_percent: float | None = Field(default=None, ge=0, le=50)
    transfer_info: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    trusted_skip_approval: bool | None = None
    success_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    show_reviews: bool | None = None
    show_team: bool | None = None
    quick_notes: (
        Annotated[
            list[
                Annotated[
                    str, StringConstraints(strip_whitespace=True, min_length=1, max_length=60)
                ]
            ],
            Field(max_length=10),
        ]
        | None
    ) = None
    returning_skip_approval: bool | None = None
    show_count: bool | None = None
    show_packages: bool | None = None
    first_visit_percent: int | None = Field(default=None, ge=0, le=100)
    max_parallel: int | None = Field(default=None, ge=0, le=100)
    hide_address: bool | None = None
    weekly_limit: int | None = Field(default=None, ge=0, le=50)
    auto_tag: Annotated[str, StringConstraints(strip_whitespace=True, max_length=30)] | None = None
    auto_tag_visits: int | None = Field(default=None, ge=0, le=500)
    map_in_reminder: bool | None = None
    approval_expiry_hours: int | None = Field(default=None, ge=0, le=24 * 14)
    birthday_percent: int | None = Field(default=None, ge=0, le=100)
    review_delay_hours: int | None = Field(default=None, ge=0, le=24 * 14)
    expense_budget_minor: int | None = Field(default=None, ge=0)
    tip_percents: list[Annotated[int, Field(ge=1, le=100)]] | None = Field(
        default=None, max_length=5
    )
    cancel_reasons: (
        list[Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=80)]]
        | None
    ) = Field(default=None, max_length=8)
    # Ready messages for WhatsApp; {nombre}, {dia} and {hora} are filled in.
    quick_replies: (
        list[Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=300)]]
        | None
    ) = Field(default=None, max_length=10)
    compact_slots: bool | None = None
    look_busy_percent: int | None = Field(default=None, ge=0, le=60)
    balance_team: bool | None = None
    amenities: Annotated[list[Amenity], Field(max_length=10)] | None = None
    posts: Annotated[list[PostItem], Field(max_length=10)] | None = None
    shortcuts: Annotated[list[ShortcutItem], Field(max_length=6)] | None = None
    zones: Annotated[list[ZoneItem], Field(max_length=30)] | None = None
    gift_card_amounts: (
        Annotated[list[Annotated[int, Field(ge=100)]], Field(max_length=6)] | None
    ) = None
    sell_packages: bool | None = None
    listed: bool | None = None
    kind: Short | None = None
    city: Short | None = None
    same_day_alert: bool | None = None
    idle_logout_minutes: int | None = Field(default=None, ge=0, le=480)
    customer_fields: Annotated[list[Tag], Field(max_length=10)] | None = None
    queue_enabled: bool | None = None
    early_percent: int | None = Field(default=None, ge=0, le=50)
    early_days: int | None = Field(default=None, ge=0, le=365)
    refund_as_credit: bool | None = None
    open_matches: bool | None = None
    queue_max: int | None = Field(default=None, ge=0, le=500)
    queue_until: (
        Annotated[str, StringConstraints(pattern=r"^$|^([01][0-9]|2[0-3]):[0-5][0-9]$")] | None
    ) = None
    queue_tolerance_minutes: int | None = Field(default=None, ge=0, le=60)
    queue_minutes_each: int | None = Field(default=None, ge=1, le=240)
    walk_in_weekdays: (
        Annotated[list[Annotated[int, Field(ge=0, le=6)]], Field(max_length=7)] | None
    ) = None
    late_cancel_hours: int | None = Field(default=None, ge=0, le=168)
    late_cancel_fee_minor: int | None = Field(default=None, ge=0)
    no_show_fee_minor: int | None = Field(default=None, ge=0)
    fee_staff_percent: int | None = Field(default=None, ge=0, le=100)
    daily_summary: bool | None = None
    weekly_summary: bool | None = None
    auto_fixed_expenses: bool | None = None
    block_with_debt: bool | None = None
    no_show_deposit_percent: int | None = Field(default=None, ge=0, le=100)
    no_show_deposit_cap_percent: int | None = Field(default=None, ge=0, le=100)
    unconfirmed_release_hours: int | None = Field(default=None, ge=0, le=72)
    new_customers_daily: int | None = Field(default=None, ge=0, le=100)
    new_customer_notice_hours: int | None = Field(default=None, ge=0, le=168)
    forgive_first_late_cancel: bool | None = None
    pencil_hours: int | None = Field(default=None, ge=1, le=168)
    overbook_daily: int | None = Field(default=None, ge=0, le=20)
    tier_silver_minor: int | None = Field(default=None, ge=0)
    tier_gold_minor: int | None = Field(default=None, ge=0)
    tier_silver_percent: int | None = Field(default=None, ge=0, le=50)
    tier_gold_percent: int | None = Field(default=None, ge=0, le=50)
    ask_nps: bool | None = None
    winback_days: int | None = Field(default=None, ge=0, le=730)
    winback_percent: int | None = Field(default=None, ge=0, le=50)
    expense_budgets: (
        Annotated[
            dict[Annotated[str, StringConstraints(max_length=40)], Annotated[int, Field(ge=0)]],
            Field(max_length=20),
        ]
        | None
    ) = None
    away_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    points_per_thousand: int | None = Field(default=None, ge=0, le=1000)
    points_online_bonus: int | None = Field(default=None, ge=0, le=10000)
    points_birthday_bonus: int | None = Field(default=None, ge=0, le=10000)
    points_referral_bonus: int | None = Field(default=None, ge=0, le=10000)
    point_value_minor: int | None = Field(default=None, ge=0)
    points_min_redeem: int | None = Field(default=None, ge=0, le=1000000)
    points_expire_days: int | None = Field(default=None, ge=0, le=3650)
    referral_reward_minor: int | None = Field(default=None, ge=0)
    referral_min_minor: int | None = Field(default=None, ge=0)
    customer_portal: bool | None = None
    embed_label: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] | None = (
        None
    )
    embed_color: Annotated[str, StringConstraints(pattern=r"^(#[0-9A-Fa-f]{6})?$")] | None = None
    # The "help me choose" guide: up to 5 questions; an empty list removes it.
    finder: Annotated[list[FinderStep], Field(max_length=5)] | None = None


# Resources


# A few words about a professional for the booking page.
Bio = Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)]


class ResourceCreate(BaseModel):
    name: ShortName
    kind: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    commission_percent: int = Field(default=0, ge=0, le=100)
    bio: Bio = ""
    specialties: Annotated[
        list[Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=30)]],
        Field(max_length=5),
    ] = []
    daily_minutes: int = Field(default=0, ge=0, le=24 * 60)
    languages: Annotated[list[ShortText], Field(max_length=6)] = []
    portfolio: Annotated[list[HttpsUrl], Field(max_length=8)] = []
    notify_new: bool = False
    hourly_rate_minor: int = Field(default=0, ge=0)
    chair_rent_minor: int = Field(default=0, ge=0)
    cleanup_minutes: int = Field(default=0, ge=0, le=120)


class ResourceUpdate(BaseModel):
    name: ShortName | None = None
    kind: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] | None = None
    is_active: bool | None = None
    commission_percent: int | None = Field(default=None, ge=0, le=100)
    bio: Bio | None = None
    specialties: (
        Annotated[
            list[
                Annotated[
                    str, StringConstraints(strip_whitespace=True, min_length=1, max_length=30)
                ]
            ],
            Field(max_length=5),
        ]
        | None
    ) = None
    # #RRGGBB, or empty to take it off.
    color: Annotated[str, StringConstraints(pattern=r"^(#[0-9A-Fa-f]{6})?$")] | None = None
    # The most bookings online in one day; 0 is no limit.
    daily_limit: int | None = Field(default=None, ge=0, le=200)
    weekly_limit: int | None = Field(default=None, ge=0, le=1000)
    # Null opens that end again.
    available_from: date | None = None
    available_until: date | None = None
    monthly_goal_minor: int | None = Field(default=None, ge=0)
    instagram: Annotated[str, StringConstraints(strip_whitespace=True, max_length=60)] | None = None
    phone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] | None = None
    online: bool | None = None
    photo_url: HttpsUrl | None = None
    daily_minutes: int | None = Field(default=None, ge=0, le=24 * 60)
    languages: Annotated[list[ShortText], Field(max_length=6)] | None = None
    portfolio: Annotated[list[HttpsUrl], Field(max_length=8)] | None = None
    notify_new: bool | None = None
    hourly_rate_minor: int | None = Field(default=None, ge=0)
    chair_rent_minor: int | None = Field(default=None, ge=0)
    cleanup_minutes: int | None = Field(default=None, ge=0, le=120)


class HoursRange(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    weekday: int = Field(ge=0, le=6, description="Monday is 0.")
    starts: time
    ends: time

    @model_validator(mode="after")
    def _starts_before_ends(self) -> HoursRange:
        if self.starts >= self.ends:
            raise ValueError("starts must be before ends")
        return self


class HoursReplace(BaseModel):
    hours: list[HoursRange] = Field(max_length=100)

    @model_validator(mode="after")
    def _no_overlaps(self) -> HoursReplace:
        by_day: dict[int, list[HoursRange]] = {}
        for item in self.hours:
            by_day.setdefault(item.weekday, []).append(item)
        for ranges in by_day.values():
            ranges.sort(key=lambda item: item.starts)
            for previous, current in pairwise(ranges):
                if current.starts < previous.ends:
                    raise ValueError("ranges of one day overlap")
        return self


class SpecialRange(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    starts: time
    ends: time

    @model_validator(mode="after")
    def _starts_before_ends(self) -> SpecialRange:
        if self.starts >= self.ends:
            raise ValueError("starts must be before ends")
        return self


class SpecialDayReplace(BaseModel):
    """The ranges for that date; an empty list goes back to the weekly hours."""

    hours: list[SpecialRange] = Field(max_length=10)

    @model_validator(mode="after")
    def _no_overlaps(self) -> SpecialDayReplace:
        ranges = sorted(self.hours, key=lambda item: item.starts)
        for previous, current in pairwise(ranges):
            if current.starts < previous.ends:
                raise ValueError("ranges overlap")
        return self


class SpecialDayRead(BaseModel):
    day: date
    hours: list[SpecialRange]


class ResourceRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    kind: str
    is_active: bool
    commission_percent: int = 0
    hours: list[HoursRange] = []
    bio: str = ""
    specialties: list[str] = []
    color: str = ""
    daily_limit: int = 0
    weekly_limit: int = 0
    available_from: date | None = None
    available_until: date | None = None
    monthly_goal_minor: int = 0
    instagram: str = ""
    phone: str = ""
    online: bool = True
    photo_url: str = ""
    daily_minutes: int = 0
    languages: list[str] = []
    portfolio: list[str] = []
    notify_new: bool = False
    hourly_rate_minor: int = 0
    chair_rent_minor: int = 0
    cleanup_minutes: int = 0
    location_id: int | None = None


class TimeOffCreate(BaseModel):
    starts_at: AwareDatetime
    ends_at: AwareDatetime
    reason: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""
    # A request for the owner to approve, instead of blocking the time at once.
    request: bool = False

    @model_validator(mode="after")
    def _starts_before_ends(self) -> TimeOffCreate:
        if self.starts_at >= self.ends_at:
            raise ValueError("starts_at must be before ends_at")
        return self


class ClosureCreate(TimeOffCreate):
    pass


class ClosureRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    starts_at: datetime
    ends_at: datetime
    reason: str


class TimeOffRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    resource_id: int
    starts_at: datetime
    ends_at: datetime
    reason: str
    # Asked by the professional, waiting for the owner's approval; it blocks nothing yet.
    pending: bool = False


# Services


class Question(BaseModel):
    """Something the business asks whoever books a service."""

    model_config = ConfigDict(from_attributes=True)

    label: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]
    required: bool = False
    # text, yes_no, choice (one of `options`) or number.
    kind: Literal["text", "yes_no", "choice", "number"] = "text"
    options: Annotated[
        list[Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=60)]],
        Field(max_length=12),
    ] = []
    # A hint under the question ("Por ejemplo: alergia al látex").
    help: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""
    # Only asked to someone who never came.
    new_only: bool = False


Questions = Annotated[list[Question], Field(max_length=10)]


class _DepositRules(BaseModel):
    @model_validator(mode="after")
    def _deposit_matches_kind(self) -> _DepositRules:
        kind = getattr(self, "deposit_kind", None)
        value = getattr(self, "deposit_value", None)
        if kind == DepositKind.PERCENT and value is not None and not 1 <= value <= 100:
            raise ValueError("a percent deposit goes from 1 to 100")
        if kind == DepositKind.FIXED and value is not None and value <= 0:
            raise ValueError("a fixed deposit must be more than 0")
        return self


# Minutes ahead a booking has to be made online: up to 30 days.
MinNotice = Annotated[int, Field(ge=0, le=30 * 24 * 60)]

# Hours before the start a customer can still cancel or move: up to 30 days.
CancelUntil = Annotated[int, Field(ge=0, le=24 * 30)]

# How many days ahead a service can be booked online: up to a year.
MaxDaysAhead = Annotated[int, Field(ge=1, le=365)]

# What the customer should know before coming.
CustomerNote = Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)]

# Weekdays, Monday 0, each once and in order.
Weekdays = Annotated[
    list[Annotated[int, Field(ge=0, le=6)]],
    Field(max_length=7),
    AfterValidator(lambda days: sorted(set(days))),
]

# A group for the service on the booking page; empty for none.
Category = Annotated[str, StringConstraints(strip_whitespace=True, max_length=60)]

# A color for the agenda: #RRGGBB, or empty for none.
ServiceColor = Annotated[str, StringConstraints(pattern=r"^(#[0-9A-Fa-f]{6})?$")]


class ServiceCreate(_DepositRules):
    name: ShortName
    description: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] = ""
    duration_minutes: int = Field(ge=5, le=24 * 60)
    # Time after each booking that stays blocked.
    buffer_minutes: int = Field(default=0, ge=0, le=240)
    rebook_days: int = Field(default=0, ge=0, le=365)
    new_customers_only: bool = False
    color: ServiceColor = ""
    was_price_minor: int = Field(default=0, ge=0)
    returning_only: bool = False
    meeting_url: HttpsUrl = ""
    photo_url: HttpsUrl = ""
    video_url: HttpsUrl = ""
    deposit_non_refundable: bool = False
    # What it includes, a line each, for the page.
    includes: list[ShortText] = Field(default=[], max_length=10)
    # Other words people search it by.
    keywords: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""
    unlisted: bool = False
    max_seats: int = Field(default=0, ge=0, le=500)
    min_days_between: int = Field(default=0, ge=0, le=365)
    featured: bool = False
    online_capacity: int = Field(default=0, ge=0, le=500)
    min_seats: int = Field(default=0, ge=0, le=500)
    only_tag: Annotated[str, StringConstraints(strip_whitespace=True, max_length=30)] = ""
    requires_service_id: int | None = None
    suggest_service_id: int | None = None
    commission_percent: int = Field(default=0, ge=0, le=100)
    price_note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    badge: Annotated[str, StringConstraints(strip_whitespace=True, max_length=20)] = ""
    once_per_customer: bool = False
    hide_duration: bool = False
    max_upcoming: int = Field(default=0, ge=0, le=50)
    slot_step_minutes: int = Field(default=0, ge=0, le=240)
    reminder_hours: int = Field(default=0, ge=0, le=24 * 7)
    arrive_early_minutes: int = Field(default=0, ge=0, le=120)
    followup_days: int = Field(default=0, ge=0, le=365)
    followup_message: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] = ""
    starts_from: time | None = None
    starts_until: time | None = None
    at_home: bool = False
    requires_approval: bool = False
    deposit_first_visit_only: bool = False
    note_hint: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""
    note_required: bool = False
    asks_attendee: bool = False
    max_per_week: int = Field(default=0, ge=0, le=50)
    available_from: date | None = None
    available_until: date | None = None
    category: Category = ""
    # Off: only the team books it, from the panel.
    online: bool = True
    # The most online bookings on one day; 0 means no limit.
    daily_limit: int = Field(default=0, ge=0, le=500)
    # The weekdays it's offered online, Monday 0; empty is every day.
    weekdays: Weekdays = []
    # What the customer should know before coming; goes with the booking and its reminder.
    customer_note: CustomerNote = ""
    # How long ahead it has to be booked online; null uses the business's.
    min_notice_minutes: MinNotice | None = None
    # How many days ahead it can be booked online; null uses the business's.
    max_days_ahead: MaxDaysAhead | None = None
    # The price is where it starts; the booking page shows it as "desde".
    price_from: bool = False
    # Up to how many hours before the start the customer can cancel or move it; null uses the
    # business's.
    cancel_until_hours: CancelUntil | None = None
    price_minor: int = Field(ge=0)
    deposit_kind: DepositKind = DepositKind.NONE
    deposit_value: int = Field(default=0, ge=0)
    # The resources that can give it (at least one).
    resource_ids: list[int] = Field(min_length=1, max_length=200)
    questions: Questions = []
    # More than 1 makes it a group class: that many people at one time on a resource.
    capacity: int = Field(default=1, ge=1, le=200)
    buffer_before_minutes: int = Field(default=0, ge=0, le=240)
    first_slot_only: bool = False
    fixed_times: Annotated[list[ClockText], Field(max_length=24)] = []
    weekly_repeat_max: int = Field(default=0, ge=0, le=12)
    price_hidden: bool = False
    consent_text: Annotated[str, StringConstraints(strip_whitespace=True, max_length=1000)] = ""
    price_options: Annotated[list[Annotated[int, Field(ge=0)]], Field(max_length=5)] = []
    ask_photo: bool = False
    variants: Annotated[list[VariantItem], Field(max_length=6)] = []
    request_only: bool = False
    group_discount_percent: int = Field(default=0, ge=0, le=80)
    members_only: bool = False
    team_note_template: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] = (
        ""
    )
    prepare_text: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] = ""


class ServiceUpdate(_DepositRules):
    name: ShortName | None = None
    description: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] | None = (
        None
    )
    duration_minutes: int | None = Field(default=None, ge=5, le=24 * 60)
    buffer_minutes: int | None = Field(default=None, ge=0, le=240)
    rebook_days: int | None = Field(default=None, ge=0, le=365)
    new_customers_only: bool | None = None
    color: ServiceColor | None = None
    was_price_minor: int | None = Field(default=None, ge=0)
    returning_only: bool | None = None
    meeting_url: HttpsUrl | None = None
    photo_url: HttpsUrl | None = None
    video_url: HttpsUrl | None = None
    deposit_non_refundable: bool | None = None
    includes: list[ShortText] | None = Field(default=None, max_length=10)
    keywords: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] | None = None
    unlisted: bool | None = None
    max_seats: int | None = Field(default=None, ge=0, le=500)
    min_days_between: int | None = Field(default=None, ge=0, le=365)
    featured: bool | None = None
    online_capacity: int | None = Field(default=None, ge=0, le=500)
    min_seats: int | None = Field(default=None, ge=0, le=500)
    only_tag: Annotated[str, StringConstraints(strip_whitespace=True, max_length=30)] | None = None
    # 0 takes it off.
    requires_service_id: int | None = Field(default=None, ge=0)
    suggest_service_id: int | None = Field(default=None, ge=0)
    commission_percent: int | None = Field(default=None, ge=0, le=100)
    price_note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] | None = (
        None
    )
    badge: Annotated[str, StringConstraints(strip_whitespace=True, max_length=20)] | None = None
    once_per_customer: bool | None = None
    hide_duration: bool | None = None
    max_upcoming: int | None = Field(default=None, ge=0, le=50)
    slot_step_minutes: int | None = Field(default=None, ge=0, le=240)
    reminder_hours: int | None = Field(default=None, ge=0, le=24 * 7)
    arrive_early_minutes: int | None = Field(default=None, ge=0, le=120)
    followup_days: int | None = Field(default=None, ge=0, le=365)
    followup_message: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None
    starts_from: time | None = None
    starts_until: time | None = None
    at_home: bool | None = None
    requires_approval: bool | None = None
    deposit_first_visit_only: bool | None = None
    note_hint: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] | None = (
        None
    )
    note_required: bool | None = None
    asks_attendee: bool | None = None
    max_per_week: int | None = Field(default=None, ge=0, le=50)
    available_from: date | None = None
    available_until: date | None = None
    category: Category | None = None
    online: bool | None = None
    daily_limit: int | None = Field(default=None, ge=0, le=500)
    weekdays: Weekdays | None = None
    customer_note: CustomerNote | None = None
    # Sent as null, the service goes back to the business's notice.
    min_notice_minutes: MinNotice | None = None
    # Sent as null, the service goes back to the business's days.
    max_days_ahead: MaxDaysAhead | None = None
    price_from: bool | None = None
    # Sent as null, the service goes back to the business's limit.
    cancel_until_hours: CancelUntil | None = None
    price_minor: int | None = Field(default=None, ge=0)
    deposit_kind: DepositKind | None = None
    deposit_value: int | None = Field(default=None, ge=0)
    resource_ids: list[int] | None = Field(default=None, min_length=1, max_length=200)
    questions: Questions | None = None
    capacity: int | None = Field(default=None, ge=1, le=200)
    is_active: bool | None = None
    buffer_before_minutes: int | None = Field(default=None, ge=0, le=240)
    first_slot_only: bool | None = None
    fixed_times: Annotated[list[ClockText], Field(max_length=24)] | None = None
    weekly_repeat_max: int | None = Field(default=None, ge=0, le=12)
    price_hidden: bool | None = None
    consent_text: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=1000)] | None
    ) = None
    price_options: Annotated[list[Annotated[int, Field(ge=0)]], Field(max_length=5)] | None = None
    ask_photo: bool | None = None
    variants: Annotated[list[VariantItem], Field(max_length=6)] | None = None
    request_only: bool | None = None
    group_discount_percent: int | None = Field(default=None, ge=0, le=80)
    members_only: bool | None = None
    team_note_template: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] | None
    ) = None
    prepare_text: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None
    ) = None


class ServiceRead(BaseModel):
    id: int
    name: str
    description: str
    duration_minutes: int
    buffer_minutes: int
    rebook_days: int = 0
    new_customers_only: bool = False
    color: str = ""
    was_price_minor: int = 0
    returning_only: bool = False
    meeting_url: str = ""
    photo_url: str = ""
    video_url: str = ""
    deposit_non_refundable: bool = False
    includes: list[str] = []
    keywords: str = ""
    unlisted: bool = False
    max_seats: int = 0
    min_days_between: int = 0
    featured: bool = False
    online_capacity: int = 0
    min_seats: int = 0
    only_tag: str = ""
    requires_service_id: int | None = None
    suggest_service_id: int | None = None
    commission_percent: int = 0
    price_note: str = ""
    badge: str = ""
    reminder_hours: int = 0
    once_per_customer: bool = False
    hide_duration: bool = False
    max_upcoming: int = 0
    slot_step_minutes: int = 0
    arrive_early_minutes: int = 0
    followup_days: int = 0
    followup_message: str = ""
    starts_from: time | None = None
    starts_until: time | None = None
    at_home: bool = False
    requires_approval: bool = False
    deposit_first_visit_only: bool = False
    note_hint: str = ""
    note_required: bool = False
    asks_attendee: bool = False
    max_per_week: int = 0
    available_from: date | None = None
    available_until: date | None = None
    category: str = ""
    online: bool = True
    daily_limit: int = 0
    weekdays: list[int] = []
    customer_note: str = ""
    min_notice_minutes: int | None = None
    max_days_ahead: int | None = None
    price_from: bool = False
    cancel_until_hours: int | None = None
    price_minor: int
    deposit_kind: DepositKind
    deposit_value: int
    deposit_minor: int
    is_active: bool
    resource_ids: list[int]
    questions: list[Question]
    capacity: int
    sort_order: int = 0
    buffer_before_minutes: int = 0
    first_slot_only: bool = False
    fixed_times: list[str] = []
    weekly_repeat_max: int = 0
    price_hidden: bool = False
    consent_text: str = ""
    price_options: list[int] = []
    ask_photo: bool = False
    variants: list[VariantItem] = []
    request_only: bool = False
    group_discount_percent: int = 0
    members_only: bool = False
    team_note_template: str = ""
    prepare_text: str = ""


# Public booking page


class PublicResourceRead(BaseModel):
    id: int
    name: str
    kind: str
    location_id: int | None = None
    # In a service: what it costs with this professional, when it's their own price.
    price_minor: int | None = None
    # A few words about the professional.
    bio: str = ""
    specialties: list[str] = []
    photo_url: str = ""
    # Away (time off of a day or more) until this day, included; null when they're working.
    away_until: date | None = None
    # The stars of their visible reviews, when the page shows reviews; null with none.
    rating_average: float | None = None
    rating_count: int = 0
    instagram: str = ""
    languages: list[str] = []
    portfolio: list[str] = []


class ResourcePriceItem(BaseModel):
    """What the service costs with one professional."""

    resource_id: int
    price_minor: int = Field(ge=0, le=10**12)


class ResourcePricesUpdate(BaseModel):
    prices: list[ResourcePriceItem] = Field(max_length=100)


class ExtraRead(BaseModel):
    """An extra a customer can add to the service."""

    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    price_minor: int
    minutes: int


class BookedExtraRead(BaseModel):
    """An extra as it was when booked."""

    name: str
    price_minor: int
    minutes: int


ExtraIds = Annotated[list[int], Field(max_length=10)]


class PublicServiceRead(BaseModel):
    id: int
    name: str
    description: str
    duration_minutes: int
    buffer_minutes: int
    price_minor: int
    deposit_minor: int
    resources: list[PublicResourceRead]
    questions: list[Question]
    # More than 1: a group class, and the customer can book for several people.
    capacity: int = 1
    extras: list[ExtraRead] = []
    # Some times cost more or less (price rules); the slots say what each costs.
    has_price_rules: bool = False
    # Only for someone's first visit.
    new_customers_only: bool = False
    # The group it shows under; empty shows it first.
    category: str = ""
    # The weekdays it's offered, Monday 0; empty is every day.
    weekdays: list[int] = []
    # What to know before coming.
    customer_note: str = ""
    # How many days ahead it can be booked, when it isn't the business's.
    max_days_ahead: int | None = None
    # The price is where it starts: the final one depends on the work.
    price_from: bool = False
    # Up to how many hours before the start it can be cancelled or moved, when it isn't the
    # business's.
    cancel_until_hours: int | None = None
    # Its color in the agenda, as #RRGGBB, which the booking page shows too; empty is none.
    color: str = ""
    # Added in the last 30 days.
    is_new: bool = False
    # A picture of it, https only; empty is none.
    photo_url: str = ""
    video_url: str = ""
    deposit_non_refundable: bool = False
    includes: list[str] = []
    keywords: str = ""
    unlisted: bool = False
    # The most people one booking can be for; 0 is up to the capacity.
    max_seats: int = 0
    # Online it starts only between these local times; null is any time.
    starts_from: time | None = None
    starts_until: time | None = None
    # Customers are asked to come this many minutes before.
    arrive_early_minutes: int = 0
    # Recommended by the business; it shows first.
    featured: bool = False
    # A group class goes ahead with at least this many people.
    min_seats: int = 0
    # Only customers the business tagged so can book it (members).
    only_tag: str = ""
    # Online, only customers who attended this other service before can book it.
    requires_service_name: str = ""
    price_note: str = ""
    # The business's own short tag for it.
    badge: str = ""
    once_per_customer: bool = False
    hide_duration: bool = False
    # The most booked online in the last 60 days (3 bookings at least).
    popular: bool = False
    # The price before, to show crossed out as an offer; 0 is none.
    was_price_minor: int = 0
    # Only for customers who already came once.
    returning_only: bool = False
    # Given by video call: the link comes with the booking.
    online_meeting: bool = False
    # Given at the customer's place: booking asks their address.
    at_home: bool = False
    # The business accepts each booking before it's taken.
    requires_approval: bool = False
    # Customers who already came book it without a deposit.
    deposit_first_visit_only: bool = False
    # What the form says to write in the note, and whether it's needed.
    note_hint: str = ""
    note_required: bool = False
    # Asks who it's for, when it isn't the one booking.
    asks_attendee: bool = False
    # The most of it a customer can book in a week; 0 is no limit.
    max_per_week: int = 0
    # Bookable only between these days, both included; null is open.
    available_from: date | None = None
    available_until: date | None = None
    weekly_repeat_max: int = 0
    price_hidden: bool = False
    consent_text: str = ""
    price_options: list[int] = []
    ask_photo: bool = False
    variants: list[VariantItem] = []
    request_only: bool = False
    group_discount_percent: int = 0
    members_only: bool = False
    prepare_text: str = ""


class ServiceOrder(BaseModel):
    # Every service's id, in the order to show them.
    ids: Annotated[list[int], Field(min_length=1, max_length=500)]


class LocationRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    address: str
    phone: str
    note: str
    sort_order: int
    is_active: bool
    resources: int = 0


class PublicBusinessRead(BaseModel):
    name: str
    slug: str
    description: str
    address: str
    # The page keeps the address for those who book.
    address_after_booking: bool = False
    phone: str
    whatsapp: str
    instagram: str
    # Bookings wait for the business to accept them.
    requires_approval: bool
    timezone: str
    currency: str
    max_days_ahead: int
    cancel_until_hours: int
    services: list[PublicServiceRead]
    # The loyalty card, when the business has one: every that many visits earn the reward.
    loyalty_visits: int = 0
    loyalty_reward: str = ""
    # Customers can pay the whole price online when booking.
    allow_full_payment: bool = False
    # When it attends, in local time: the weekly hours of whoever gives its services, joined
    # where they overlap. A weekday with none is closed.
    opening_hours: list[HoursRange] = []
    # Visible reviews: the average of their stars, how many, and the last ten.
    rating_average: float | None = None
    rating_count: int = 0
    reviews: list[PublicReviewRead] = []
    # Rules the customer accepts when booking; empty asks nothing.
    booking_policy: str = ""
    # A notice from the business at the top of the page; empty shows none.
    announcement: str = ""
    online_paused: bool = False
    online_paused_until: date | None = None
    # The business's own color for its page, #RRGGBB; empty uses Turnos's.
    brand_color: str = ""
    # Questions customers ask, with the business's answers.
    faq: list[FaqItem] = []
    website: str = ""
    facebook: str = ""
    tiktok: str = ""
    # How customers can pay at the business: cash, transfer, card, other.
    accepted_methods: list[str] = []
    # The business's own words on how it uses customers' data; empty shows none.
    privacy_policy: str = ""
    # A picture for the top of the page; empty is none.
    cover_url: str = ""
    # Customers say they arrived from a screen at the door.
    door_check_in: bool = False
    # Reasons to pick from when cancelling; empty asks in their own words.
    cancel_reasons: list[str] = []
    # Booking needs the business's code (a private page).
    needs_code: bool = False
    ask_insurance: bool = False
    # The form needs the customer's ID number.
    ask_document: bool = False
    gallery: list[str] = []
    no_slots_message: str = ""
    # The booking page books whoever is free, without offering to pick.
    hide_resource_choice: bool = False
    cancel_reason_required: bool = False
    # Paying it all online takes this percent off.
    full_payment_discount_percent: int = 0
    late_tolerance_minutes: int = 0
    ask_invoice: bool = False
    ask_emergency: bool = False
    # Coupons the business shows to everyone.
    promos: list[PublicPromo] = []
    # A new customer booking with a friend's code gets this percent off; 0 is no referrals.
    referral_percent: int = 0
    # How to pay by transfer, as the business wrote it.
    transfer_info: str = ""
    # The business's words right after someone books.
    success_message: str = ""
    # The team section shows on the page.
    show_team: bool = True
    # The tax prices include, to say so on the page; 0 says nothing.
    tax_percent: float = 0
    # Bookings the business attended, when it shows the count; null when it doesn't.
    attended_count: int | None = None
    # The session packages it sells, when it shows them.
    packages: list[PublicPackage] = []
    # A customer's first booking in their birthday month takes this percent off.
    birthday_percent: int = 0
    first_visit_percent: int = 0
    # Online bookings starting within these hours cost this percent less; 0 hours is none.
    last_minute_hours: int = 0
    last_minute_percent: int = 0
    # What the booking form asks: an email it needs, and optional birthday and how they heard.
    require_email: bool = False
    ask_birthday: bool = False
    ask_heard_from: bool = False
    # When it will be closed soon (the next 60 days), so customers know before looking.
    closures: list[PublicClosureRead] = []
    amenities: list[str] = []
    posts: list[PostItem] = []
    shortcuts: list[ShortcutItem] = []
    zones: list[ZoneItem] = []
    gift_card_amounts: list[int] = []
    sell_packages: bool = False
    queue_enabled: bool = False
    early_percent: int = 0
    early_days: int = 0
    open_matches: bool = False
    products: list[PublicProduct] = []
    walk_in_weekdays: list[int] = []
    late_cancel_hours: int = 0
    late_cancel_fee_minor: int = 0
    no_show_fee_minor: int = 0
    has_plans: bool = False
    away_message: str = ""
    ask_nps: bool = False
    # Its branches, when it has more than one place; each resource says where it works.
    locations: list[LocationRead] = []
    # It gives loyalty points (and what one is worth), and customers have their own page.
    points_per_thousand: int = 0
    point_value_minor: int = 0
    customer_portal: bool = False
    # The "help me choose" guide, with only services on the page.
    finder: list[FinderStep] = []
    # Minutes the team is running late today; 0 is on time.
    delay_minutes: int = 0


class PublicClosureRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    starts_at: datetime
    ends_at: datetime
    reason: str


class SlotRead(BaseModel):
    starts_at: datetime
    ends_at: datetime
    # Who is free then; booking without a resource takes the first.
    resource_ids: list[int]
    # For a group class: the most people that can still book this time on one resource.
    seats_left: int | None = None
    # The price per person at this time, with its price rule, before extras and codes.
    price_minor: int | None = None
    rule_name: str = ""


class AvailabilityRead(BaseModel):
    date: date
    slots: list[SlotRead]


class SoonestRead(BaseModel):
    service_id: int
    # Its first free time soon, or none.
    starts_at: datetime | None


class FreeDayRead(BaseModel):
    date: date
    # How many start times are free that day.
    free: int


class FreeDaysRead(BaseModel):
    days: list[FreeDayRead]


class NextFreeRead(BaseModel):
    """The first day with a free time and its times; no day when none has one."""

    date: date | None
    slots: list[SlotRead]


class CustomerIn(BaseModel):
    full_name: Name
    phone: Phone
    email: Email | None = None
    # Ticked "send me promotions" when booking. Leaving it out keeps what they said before.
    accepts_marketing: bool | None = None
    # Their birthday, when the page asks; it's kept only if the business didn't have one.
    birth_month: int | None = Field(default=None, ge=1, le=12)
    birth_day: int | None = Field(default=None, ge=1, le=31)


class PublicProduct(BaseModel):
    """A product customers can ask to pick up at their visit."""

    id: int
    name: str
    price_minor: int
    category: str = ""


class ProductPick(BaseModel):
    id: int
    quantity: int = Field(default=1, ge=1, le=20)


class PublicBookingCreate(BaseModel):
    service_id: int
    # None books whoever is free at that time.
    resource_id: int | None = None
    starts_at: AwareDatetime
    customer: CustomerIn
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] = ""
    # One answer per question of the service, in order.
    answers: list[Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)]] = Field(
        default=[], max_length=10
    )
    # People it's for, only more than 1 in a group class. The price is per person.
    seats: SEATS = 1
    coupon_code: Code | None = None
    gift_card_code: Code | None = None
    extra_ids: ExtraIds = []
    # Pay the whole price online now, where the business allows it.
    pay_in_full: bool = False
    # Use a session of a package the customer (by phone) bought, when one covers the service.
    use_package: bool = False
    # Needed when the business has a booking policy.
    accept_policy: bool = False
    # Where to go, needed for a service given at the customer's place.
    address: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] = ""
    heard_from: HeardFrom = ""
    # Who it's for, for a service that asks.
    attendee_name: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""
    # The code of a private booking page.
    access_code: Annotated[str, StringConstraints(strip_whitespace=True, max_length=30)] = ""
    # Where the link came from (?origen=), letters, digits, dashes and underscores.
    ref: Annotated[str, StringConstraints(pattern=r"^[A-Za-z0-9_-]{0,40}$")] = ""
    # Their health insurance and member number, when the business asks.
    insurance: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""
    # Who to call in an emergency, where the business asks.
    emergency_contact: Annotated[str, StringConstraints(strip_whitespace=True, max_length=160)] = ""
    # A friend's referral code, from a ?amigo= link.
    referral_code: Annotated[str, StringConstraints(strip_whitespace=True, max_length=8)] = ""
    # The tax ID (CUIT) for an invoice, where the business offers it.
    invoice_tax_id: Annotated[
        str, StringConstraints(strip_whitespace=True, pattern=r"^[0-9-]{0,20}$")
    ] = ""
    # Their ID number, needed when the business asks.
    document: Annotated[
        str, StringConstraints(strip_whitespace=True, pattern=r"^[A-Za-z0-9. -]{0,20}$")
    ] = ""
    # A field people never see on the page; anything in it is a bot's.
    website: Annotated[str, StringConstraints(max_length=200)] = ""
    # The service's consent, where it has one.
    accept_consent: bool = False
    # The zone of a booking at the customer's place, one of the business's.
    zone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=80)] = ""
    # A price from the service's options ("pagá lo que puedas").
    price_option: int | None = Field(default=None, ge=0)
    # Which of the service's versions (its place in the list).
    variant: int | None = Field(default=None, ge=0, le=5)
    # Products to pick up at the visit.
    products: Annotated[list[ProductPick], Field(max_length=10)] = []
    # The same time this many more weeks, where the service allows.
    repeat_weeks: int = Field(default=0, ge=0, le=12)
    # The phone of who it's for, when booking for someone else.
    attendee_phone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    # Places looked for, for other people to join, and a note.
    open_spots: int = Field(default=0, ge=0, le=10)
    open_note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""
    # Something they need to come (a ramp, a quiet room).
    access_need: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""
    # The code of a link the business sent that works once.
    link_code: Annotated[str, StringConstraints(strip_whitespace=True, max_length=16)] = ""


class BookingReviewRead(BaseModel):
    """A booking that needs someone to look at it: `approve` waits for approval, `refund` has a
    deposit to give back, `close` already ended and isn't marked attended or no-show."""

    reason: Literal["approve", "refund", "close"]
    booking: BookingRead


class QuoteCreate(BaseModel):
    service_id: int
    seats: SEATS = 1
    coupon_code: Code | None = None
    gift_card_code: Code | None = None
    extra_ids: ExtraIds = []
    # The time, for its price rule; without it no rule applies.
    starts_at: AwareDatetime | None = None
    pay_in_full: bool = False
    # The professional the customer picked, for their own price.
    resource_id: int | None = None
    variant: int | None = Field(default=None, ge=0, le=5)
    zone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=80)] = ""
    price_option: int | None = Field(default=None, ge=0)


class QuoteRead(BaseModel):
    """What the booking would cost with the codes given, before booking."""

    price_minor: int
    discount_minor: int
    deposit_minor: int
    gift_card_minor: int
    # What's left to pay online now.
    to_pay_minor: int
    gift_card_balance_minor: int | None
    # Of the price: what the extras add and what a price rule changes, for everyone booked.
    extras_minor: int = 0
    adjustment_minor: int = 0
    rule_name: str = ""
    # How much longer the extras make it.
    extra_minutes: int = 0
    # The last-minute discount is in the adjustment.
    last_minute: bool = False


class BookingMove(BaseModel):
    starts_at: AwareDatetime
    resource_id: int | None = None


class PublicBookingRead(BaseModel):
    """A booking as its customer sees it through their link."""

    business_name: str
    business_slug: str
    service_id: int
    service_name: str
    resource_id: int
    resource_name: str
    customer_name: str
    status: BookingStatus
    starts_at: datetime
    ends_at: datetime
    price_minor: int
    deposit_minor: int
    currency: str
    # The customer's code to bring friends, while the business gives a percent for it.
    referral_code: str = ""
    referral_percent: int = 0
    # How to pay by transfer, while something is left to pay.
    transfer_info: str = ""
    credit_minor: int = 0
    # Something to add, offered right after booking.
    suggested_service_id: int | None = None
    suggested_service_name: str = ""
    # A new time the business proposed, waiting for the customer's answer.
    proposed_starts_at: datetime | None = None
    deposit_paid: bool
    refund_due: bool
    # Until when a pending booking keeps its time without the deposit.
    hold_expires_at: datetime | None
    # Where to pay the deposit while it's pending.
    checkout_url: str | None
    # Whether the customer can still cancel or move it with the link, and until when.
    can_change: bool
    change_until: datetime
    # When the customer said they're coming.
    attendance_confirmed_at: datetime | None = None
    # When the customer said they're already there.
    arrived_at: datetime | None = None
    # Why it was cancelled, when someone said.
    cancel_reason: str = ""
    # The video call's link, for a service given online, while the booking is active.
    meeting_url: str = ""
    customer_address: str = ""
    attendee_name: str = ""
    note: str = ""
    late_minutes: int | None = None
    # How many more times the customer can move it; null is no limit.
    moves_left: int | None = None
    # Whether cancelling now gives the paid deposit back.
    refund_if_cancelled: bool = False
    # The service's notes for the customer: what to know before coming.
    customer_note: str = ""
    seats: int = 1
    discount_minor: int = 0
    gift_card_minor: int = 0
    paid_with_package: bool = False
    # Their loyalty card at the business, when it has one: stamps so far of how many.
    loyalty_stamps: int = 0
    loyalty_visits: int = 0
    loyalty_reward: str = ""
    # A booking they came to can get one review; null until they leave it.
    review_rating: int | None = None
    extras: list[BookedExtraRead] = []
    adjustment_minor: int = 0
    paid_in_full: bool = False
    # What's left to pay of the price, and whether it can be paid online now.
    rest_due_minor: int = 0
    can_pay_rest: bool = False
    # Where to pay it, once asked.
    rest_checkout_url: str | None = None
    # The business's time zone, so its times read as the business's clock.
    timezone: str = ""
    # A short code to tell the business, not secret.
    code: str = ""
    # Where the business is; shown once booked, also when its page hides it.
    business_address: str = ""
    # What the business wants this customer to know, on all their bookings.
    customer_public_note: str = ""
    # After a good review: where to leave one on Google too.
    google_review_url: str = ""
    # Come this many minutes before the time.
    arrive_early_minutes: int = 0
    # The customer asked for no more messages from the business.
    messages_off: bool = False
    # Which visit to the business this is for them (1 is their first).
    visit_number: int = 1
    # Sessions left on the package that paid it.
    package_sessions_left: int | None = None
    # Pictures they attached, and whether one is the deposit's transfer.
    photos: int = 0
    transfer_sent: bool = False
    online_tip_minor: int = 0
    open_spots: int = 0
    open_note: str = ""
    products: list[dict[str, object]] = []
    zone: str = ""
    # They asked to hear of an earlier time.
    waiting_earlier: bool = False
    # They asked the business to delete their data.
    deletion_requested: bool = False
    # Whether the business takes online tips (a completed booking can leave one).
    website: str = ""
    prepare_text: str = ""
    access_need: str = ""
    on_the_way_at: datetime | None = None
    # What they owe the business in fees, and the fee if they cancelled now.
    debt_minor: int = 0
    cancel_fee_minor: int = 0
    # Their membership, and the bookings it still includes this month.
    membership_name: str = ""
    included_left: int = 0
    contact_preference: str = ""
    # The customer's level by what they spent in the last year: "", "silver" or "gold".
    tier: str = ""
    tier_percent: int = 0
    refunded_minor: int = 0
    ask_nps: bool = False
    # The customer's loyalty points, what one is worth and whether they can use them now.
    points: int = 0
    point_value_minor: int = 0
    can_redeem_points: bool = False
    credit_minor_left: int = 0
    # The branch the booking is at.
    location_name: str = ""
    location_address: str = ""
    location_note: str = ""
    # Forms still to fill: [{name, url}], the url a path on the web.
    pending_forms: list[dict[str, str]] = []
    # The visit's before and after pictures the team shared: [{id, kind}].
    visit_photos: list[dict[str, Any]] = []
    # Minutes the business is running late today, for a booking of today still to come.
    delay_minutes: int = 0


class PublicBookingCreated(PublicBookingRead):
    # The customer's private link to see, cancel or move the booking. Shown only once.
    manage_url: str
    manage_token: str
    # With repeat_weeks: the weeks also booked at the same time, and those that weren't free.
    repeated: list[AwareDatetime] = []
    skipped: list[AwareDatetime] = []


# Panel bookings


class BookingCustomerRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    full_name: str
    phone: str
    email: str | None
    tags: list[str]
    trusted: bool
    alert: str = ""
    insurance: str = ""
    document: str = ""
    emergency_contact: str = ""
    birth_month: int | None = None
    birth_day: int | None = None


class AnswerRead(BaseModel):
    question: str
    answer: str


class NamedRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str


class ServiceNamedRead(NamedRead):
    color: str = ""


class BookingRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    status: BookingStatus
    source: BookingSource
    service: ServiceNamedRead
    resource: NamedRead
    customer: BookingCustomerRead
    starts_at: datetime
    ends_at: datetime
    price_minor: int
    deposit_minor: int
    currency: str
    deposit_paid: bool
    refund_due: bool
    hold_expires_at: datetime | None
    note: str
    answers: list[AnswerRead]
    attendance_confirmed_at: datetime | None
    # When the customer said, with their link, that they're already there.
    arrived_at: datetime | None = None
    series_id: str | None
    seats: int
    discount_minor: int
    coupon_code: str | None
    gift_card_minor: int
    credit_minor: int = 0
    proposed_starts_at: datetime | None = None
    flagged: bool = False
    customer_package_id: int | None
    cancelled_by: CancelledBy | None
    created_at: datetime
    extras: list[BookedExtraRead] = []
    adjustment_minor: int = 0
    paid_in_full: bool = False
    counter_paid_minor: int = 0
    staff_note: str = ""
    policy_accepted_at: datetime | None = None
    cancel_reason: str = ""
    customer_address: str = ""
    heard_from: str = ""
    move_count: int = 0
    attendee_name: str = ""
    late_minutes: int | None = None
    late_at: datetime | None = None
    ref: str = ""
    code: str = ""
    labels: list[str] = []
    invoice_tax_id: str = ""
    # What's left to pay of the price, in the agenda's list.
    rest_due_minor: int = 0
    # In the agenda: how many times the customer came before this booking.
    visits_before: int | None = None
    # Who on the team booked it from the panel; empty for online bookings.
    created_by_name: str = ""
    consent_at: datetime | None = None
    zone: str = ""
    products: list[dict[str, object]] = []
    open_spots: int = 0
    open_note: str = ""
    online_tip_minor: int = 0
    attendee_phone: str = ""
    started_at: datetime | None = None
    finished_at: datetime | None = None
    access_need: str = ""
    on_the_way_at: datetime | None = None
    tentative_until: datetime | None = None
    overbooked: bool = False
    refunded_minor: int = 0


class StaffNoteUpdate(BaseModel):
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=1000)]


class TodoCreate(BaseModel):
    text: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=200)]
    resource_id: int | None = None
    due_on: date | None = None
    customer_id: int | None = None
    repeat: Literal["", "weekly", "monthly"] = ""


class TodoUpdate(BaseModel):
    """Leave a field out to keep it."""

    done: bool | None = None
    text: (
        Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=200)]
        | None
    ) = None


class TodoRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    text: str
    resource_id: int | None
    due_on: date | None
    done_at: datetime | None
    created_at: datetime
    customer_id: int | None = None
    repeat: str = ""


class FlagUpdate(BaseModel):
    flagged: bool


class Proposal(BaseModel):
    """A new time the business proposes for a booking; the customer answers from their link."""

    starts_at: datetime


class ProposalAnswer(BaseModel):
    accept: bool


class CreditChange(BaseModel):
    """Money added to (or, negative, taken from) a customer's credit, and why."""

    amount_minor: int = Field(ge=-100_000_000, le=100_000_000)
    reason: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""


class DurationChange(BaseModel):
    """How long one booking takes now (it ran over, it'll be shorter)."""

    minutes: int = Field(ge=5, le=24 * 60)


class CompletedCount(BaseModel):
    completed: int


class PublicPackage(BaseModel):
    id: int
    name: str
    sessions: int
    price_minor: int
    # Days it lasts from the purchase; null is no end.
    valid_days: int | None = None
    service_names: list[str] = []


class PublicPromo(BaseModel):
    code: str
    kind: CouponKind
    value: int
    valid_until: date | None = None
    valid_from: date | None = None
    min_price_minor: int = 0


class PriceChange(BaseModel):
    """A new price for one booking (a courtesy, a surcharge), and why."""

    price_minor: int = Field(ge=0)
    reason: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""


class CancelUpcoming(BaseModel):
    reason: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""


class CancelledCount(BaseModel):
    cancelled: int


class LabelsUpdate(BaseModel):
    labels: Annotated[list[Tag], Field(max_length=5)]


class PanelBookingCreate(BaseModel):
    """A booking the business takes itself (by phone, at the counter): confirmed at once, with no
    deposit asked, at any time the resource is free."""

    service_id: int
    resource_id: int
    starts_at: AwareDatetime
    customer: CustomerIn
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] = ""
    seats: SEATS = 1
    extra_ids: ExtraIds = []
    # Pencilled in: it frees itself after the business's pencil hours unless confirmed.
    tentative: bool = False
    # Put over another booking on purpose (an extra booking), within the day's limit.
    overbook: bool = False


class RecurringBookingCreate(PanelBookingCreate):
    """The same booking every `every_weeks` weeks, `count` times in all, at the same local time."""

    every_weeks: int = Field(default=1, ge=1, le=4)
    count: int = Field(ge=2, le=52)
    # A weekly series books the service alone.
    extra_ids: Annotated[list[int], Field(max_length=0)] = []


class RecurringBookingsRead(BaseModel):
    series_id: str
    created: list[BookingRead]
    # The times that were already taken, so they weren't booked.
    skipped: list[datetime]


class SeriesCancelled(BaseModel):
    cancelled: int


class BookingStatusUpdate(BaseModel):
    status: Literal[
        BookingStatus.CONFIRMED,
        BookingStatus.CANCELLED,
        BookingStatus.COMPLETED,
        BookingStatus.NO_SHOW,
    ]
    # Set when confirming a booking whose deposit came another way (cash, transfer).
    deposit_paid: bool | None = None
    # Set once the business gave a deposit back.
    refund_due: bool | None = None
    # With a cancel: why, for the record and for the customer.
    cancel_reason: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""


class CancelBody(BaseModel):
    """Why the customer cancels, if they want to say."""

    reason: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""


# Payments


class MockPaymentRead(BaseModel):
    reference: str
    business_name: str
    service_name: str
    amount_minor: int
    currency: str
    status: str
    # The whole price rather than a deposit.
    paid_in_full: bool = False
    # What was left after the deposit.
    rest: bool = False


class MockPaymentResult(BaseModel):
    approved: bool


# Customers

Tag = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=30)]


class CustomerRead(BaseModel):
    """A customer with what the business knows of them."""

    id: int
    full_name: str
    phone: str
    email: str | None
    notes: str
    alert: str = ""
    tags: list[str]
    blocked: bool
    blocked_reason: str = ""
    contact_preference: str = ""
    preferred_name: str = ""
    # Their next booking that's still on, if any.
    next_booking_at: datetime | None = None
    trusted: bool
    bookings: int
    completed: int
    no_shows: int
    cancelled: int
    # What they paid for the bookings they came to, in minor units.
    spent_minor: int
    last_visit: datetime | None
    accepts_marketing: bool = False
    no_messages: bool = False
    insurance: str = ""
    document: str = ""
    emergency_contact: str = ""
    address: str = ""
    company: str = ""
    archived: bool = False
    public_note: str = ""
    # The service they came for most among their last bookings; empty with none.
    favorite_service_name: str = ""
    # Who attended them last time, and when they're due back by the service's return days.
    last_resource_name: str = ""
    due_back_on: date | None = None
    referral_code: str = ""
    referred_by_name: str = ""
    # How many new customers came with their code.
    referrals: int = 0
    preferred_resource_id: int | None = None
    credit_minor: int = 0
    # Stamps on their loyalty card, and whether a reward waits to be given.
    loyalty_stamps: int = 0
    reward_ready: bool = False
    # "MM-DD", without the year.
    birthday: str | None = None
    # When they first came (an attended booking); null until they do.
    first_visit: datetime | None = None
    # The business's own fields.
    fields: dict[str, str] = {}
    # When they asked, from their link, that their data be deleted.
    deletion_requested_at: datetime | None = None


class CustomerDetail(CustomerRead):
    history: list[BookingRead]
    # The weekday (Monday 0) and hour they usually come, from 3 visits or more.
    usual_weekday: int | None = None
    usual_hour: int | None = None


class CustomerUpdate(BaseModel):
    full_name: Name | None = None
    email: Email | None = None
    notes: Annotated[str, StringConstraints(strip_whitespace=True, max_length=1000)] | None = None
    # Shown on every booking of theirs in the agenda; empty takes it off.
    alert: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] | None = None
    tags: Annotated[list[Tag], Field(max_length=10)] | None = None
    blocked: bool | None = None
    blocked_reason: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] | None
    ) = None
    contact_preference: Literal["", "whatsapp", "llamada", "email", "sms"] | None = None
    preferred_name: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=60)] | None
    ) = None
    trusted: bool | None = None
    # The customer told the business they want (or don't want) promotions.
    accepts_marketing: bool | None = None
    no_messages: bool | None = None
    insurance: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] | None = (
        None
    )
    document: (
        Annotated[str, StringConstraints(strip_whitespace=True, pattern=r"^[A-Za-z0-9. -]{0,20}$")]
        | None
    ) = None
    emergency_contact: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=160)] | None
    ) = None
    address: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None = None
    company: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] | None = None
    archived: bool | None = None
    public_note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None = (
        None
    )
    # Who usually attends them; 0 takes it off.
    preferred_resource_id: int | None = Field(default=None, ge=0)
    # "MM-DD" sets it; an empty string takes it off.
    birthday: Annotated[str, StringConstraints(pattern=r"^(\d{2}-\d{2})?$")] | None = None
    # The business's own fields; an empty value takes one off.
    fields: (
        Annotated[
            dict[Tag, Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)]],
            Field(max_length=10),
        ]
        | None
    ) = None

    @model_validator(mode="after")
    def _real_birthday(self) -> CustomerUpdate:
        if self.birthday:
            month, day = (int(part) for part in self.birthday.split("-"))
            # 2000 is a leap year, so February 29 counts.
            try:
                date(2000, month, day)
            except ValueError as error:
                raise ValueError("not a date") from error
        return self


class BirthdayRead(BaseModel):
    customer_id: int
    full_name: str
    birthday: str
    # 0 is today.
    days_until: int


class CustomerImport(BaseModel):
    """A CSV with a header row: nombre (or name), telefono (or phone) and, optionally, email,
    etiquetas (tags, separated by ;) and notas (notes)."""

    csv: Annotated[str, StringConstraints(max_length=1_000_000)]


class ImportSkip(BaseModel):
    line: int
    reason: str


class CustomerImportRead(BaseModel):
    created: int
    updated: int
    skipped: list[ImportSkip]


class CampaignAudience(BaseModel):
    # Only customers with this tag; none is everyone who accepts promotions.
    tag: Tag | None = None
    # Only those whose last visit was at least this many days ago and have nothing booked.
    inactive_days: int | None = Field(default=None, ge=7, le=3650)


class CampaignCreate(CampaignAudience):
    # {nombre} is replaced by each customer's first name.
    body: Annotated[str, StringConstraints(strip_whitespace=True, min_length=5, max_length=500)]
    # Later: the messages go out at that time, and the campaign can be cancelled until then.
    send_at: AwareDatetime | None = None


class CampaignRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    body: str
    tag: str | None
    inactive_days: int | None
    recipients: int
    created_at: datetime
    send_at: datetime | None = None
    cancelled_at: datetime | None = None


class AudienceRead(BaseModel):
    recipients: int


# Messages and waitlist


class NotificationRead(BaseModel):
    """A message in the outbox. Nothing is really sent yet: `sent` means it would have gone out."""

    id: int
    kind: str
    channel: str
    to: str
    customer_name: str
    booking_id: int | None
    body: str
    send_at: datetime
    # scheduled, sent, cancelled (a reminder replaced) or skipped (the booking stopped being active)
    status: str


PartOfDay = Literal["", "morning", "afternoon"]


class WaitlistCreate(BaseModel):
    service_id: int
    day: date
    customer: CustomerIn
    part_of_day: PartOfDay = ""
    resource_id: int | None = None
    from_hour: int | None = Field(default=None, ge=0, le=23)
    until_hour: int | None = Field(default=None, ge=1, le=24)


class WaitlistRead(BaseModel):
    id: int
    service_id: int
    service_name: str
    day: date
    customer_name: str
    customer_phone: str
    notified_at: datetime | None
    created_at: datetime
    part_of_day: str = ""
    request: bool = False
    note: str = ""
    booking_id: int | None = None
    resource_id: int | None = None
    resource_name: str = ""
    from_hour: int | None = None
    until_hour: int | None = None


class WaitlistJoined(BaseModel):
    service_name: str
    day: date


# Reviews


class ReviewCreate(BaseModel):
    rating: int = Field(ge=1, le=5)
    comment: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] = ""
    praise: Annotated[list[Praise], Field(max_length=6)] = []
    nps: int | None = Field(default=None, ge=0, le=10)


class PublicReviewRead(BaseModel):
    # Only the first name, so a review doesn't say who booked.
    first_name: str
    rating: int
    comment: str
    created_at: datetime
    reply: str = ""
    replied_at: datetime | None = None
    pinned: bool = False
    praise: list[str] = []


class ReviewRead(BaseModel):
    id: int
    booking_id: int
    customer_name: str
    service_name: str
    rating: int
    comment: str
    hidden: bool
    created_at: datetime
    reply: str = ""
    replied_at: datetime | None = None
    pinned: bool = False
    praise: list[str] = []


class ReviewUpdate(BaseModel):
    """Leave a field out to keep it. An empty reply takes the answer down."""

    hidden: bool | None = None
    pinned: bool | None = None
    reply: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] | None = None


# Reports


class ServiceReport(BaseModel):
    service_id: int
    name: str
    bookings: int
    completed: int
    revenue_minor: int
    cancelled: int = 0
    no_shows: int = 0
    # Customers whose first attended visit ever was this service, in the period.
    new_customers: int = 0
    # What the attended ones earned on average; 0 with none.
    average_ticket_minor: int = 0
    # The stars of reviews left in the period for its bookings; null with none.
    rating_average: float | None = None


class CategoryReport(BaseModel):
    """The services of one category together; an empty category is those without one."""

    category: str
    bookings: int
    completed: int
    revenue_minor: int


class ResourceReport(BaseModel):
    resource_id: int
    name: str
    bookings: int
    booked_minutes: int
    working_minutes: int
    # Booked minutes over working minutes, 0 to 1; null without working hours.
    occupancy: float | None
    # What its attended bookings earned, and the professional's commission on it.
    revenue_minor: int = 0
    commission_minor: int = 0
    # The stars of reviews left in the period for its bookings; null with none.
    rating_average: float | None = None
    no_shows: int = 0
    cancelled: int = 0
    reviews: int = 0
    # The time of its attended bookings (a group class counts once).
    attended_minutes: int = 0
    # What its attended bookings were worth on average; null without any.
    average_ticket_minor: int | None = None
    # Different customers it attended in the period.
    customers: int = 0
    # What it earned per hour attended; null with no time attended.
    revenue_per_hour_minor: int | None = None
    # Its own goal for the month, when it has one; 0 is none.
    goal_minor: int = 0
    # Customers whose first attended visit ever was with them, in the period.
    new_customers: int = 0
    # Tips paid at the counter for their bookings in the period.
    tips_minor: int = 0
    # Their no-shows out of their bookings that weren't cancelled; null with none.
    no_show_rate: float | None = None
    # What they attended by service, most earned first.
    services: list[ServiceCount] = []


class PeriodTotals(BaseModel):
    """The main counts of a period, to compare with."""

    from_day: date
    to_day: date
    bookings: int
    completed: int
    no_shows: int
    cancelled: int
    revenue_minor: int


class ExpenseBudget(BaseModel):
    """The month of the report's last day: its expenses against the business's budget."""

    month: date
    budget_minor: int
    expenses_minor: int


class MonthGoal(BaseModel):
    """The month of the report's last day against the business's goal."""

    month: date
    goal_minor: int
    revenue_minor: int


class ReasonCount(BaseModel):
    reason: str
    count: int


class ProductCategoryReport(BaseModel):
    """The products of one category together; empty is those without one."""

    category: str
    quantity: int
    revenue_minor: int


class ProductReport(BaseModel):
    product_id: int
    name: str
    quantity: int
    revenue_minor: int
    # The revenue less what they cost at today's cost; null when the cost isn't set.
    margin_minor: int | None = None


class ExpenseCategoryReport(BaseModel):
    category: str
    amount_minor: int


class NoShowCustomer(BaseModel):
    customer_id: int
    name: str
    no_shows: int


class TopCustomer(BaseModel):
    """A customer by what their attended bookings in the period came to."""

    customer_id: int
    name: str
    visits: int
    spent_minor: int


class BusyHour(BaseModel):
    # 0 is Monday, in the business's time zone.
    weekday: int
    hour: int
    bookings: int


class ActivityRead(BaseModel):
    id: int
    at: datetime
    action: str
    # Who did it; empty once their account is gone.
    user_name: str
    booking_id: int | None
    customer_name: str
    service_name: str
    booking_starts_at: datetime | None
    status: str
    amount_minor: int | None
    moved_to: datetime | None


class ReportRead(BaseModel):
    """What happened between two days, both included, in the business's time zone."""

    from_day: date
    to_day: date
    currency: str
    bookings: int
    confirmed: int
    completed: int
    no_shows: int
    cancelled: int
    expired: int
    # Prices of the bookings that came, in minor units.
    revenue_minor: int
    # Deposits paid for bookings in the period.
    deposits_minor: int
    # No-shows over bookings that came or should have, 0 to 1.
    no_show_rate: float | None
    occupancy: float | None
    new_customers: int
    rating_average: float | None
    reviews: int
    services: list[ServiceReport]
    resources: list[ResourceReport]
    # The most booked weekday and hour pairs, most first, ten at most; cancelled and expired
    # bookings don't count.
    busy_hours: list[BusyHour] = []
    # Every weekday and hour with bookings, for a grid of the week.
    hour_grid: list[BusyHour] = []
    # The customers whose attended bookings came to the most, most first, ten at most.
    top_customers: list[TopCustomer] = []
    # The same number of days right before, to compare with.
    previous: PeriodTotals | None = None
    # The month of the last day, against the monthly goal; null when there's no goal.
    month_goal: MonthGoal | None = None
    expense_budget: ExpenseBudget | None = None
    # The services by their category, most revenue first; empty when no service has one.
    categories: list[CategoryReport] = []
    # Customers with an attended booking in the period, and how many of them had come before.
    customers_came: int = 0
    returning_customers: int = 0
    # Customers who came twice or more in the period.
    repeat_customers: int = 0
    # Days between one attended visit and the next of the same customer, on average; null
    # without customers who came twice.
    average_days_between_visits: float | None = None
    # Where the bookings that weren't left to expire came from: the booking page or the app,
    # or the panel.
    online_bookings: int = 0
    panel_bookings: int = 0
    # What the bookings that came were worth on average; null when nobody came.
    average_ticket_minor: int | None = None
    # Bookings by weekday, Monday first; cancelled and expired ones don't count.
    weekdays: list[int] = []
    # What the attended bookings earned on each weekday, Monday first.
    weekday_revenue: list[int] = []
    # The same days a year before, to compare with.
    year_ago: PeriodTotals | None = None
    # What the attended bookings earned by where they were booked.
    online_revenue_minor: int = 0
    panel_revenue_minor: int = 0
    # How far ahead online bookings were made, on average, in hours; null with none.
    average_lead_hours: float | None = None
    # Why bookings were cancelled, most first; "" is no reason given.
    cancel_reasons: list[ReasonCount] = []
    # How customers said they heard of the business, most first, when the page asks.
    heard_from: list[ReasonCount] = []
    # Online bookings by the link's origin (?origen=), most first.
    refs: list[ReasonCount] = []
    # Cancelled less than 24 hours before their time.
    late_cancellations: int = 0
    # The customers with most no-shows in the period, most first (up to 5).
    top_no_shows: list[NoShowCustomer] = []
    # Products sold at the counter in the period, most revenue first.
    products: list[ProductReport] = []
    product_categories: list[ProductCategoryReport] = []
    # The tags of the customers who came, each customer once.
    tags: list[ReasonCount] = []
    # The period's expenses by category, most first.
    expense_categories: list[ExpenseCategoryReport] = []
    # Gift cards sold in the period and what bookings paid with them; packages sold and their
    # price; how many bookings used each coupon.
    # What coupons, the full-payment discount and changed prices took off bookings that weren't
    # cancelled or expired.
    discounts_minor: int = 0
    # Cancellations in the period by who cancelled.
    cancelled_by_customer: int = 0
    cancelled_by_business: int = 0
    # New customers in the period who came with someone's referral code.
    referrals: int = 0
    # Attended revenue from customers on their first visit, and from those who came before.
    first_visit_revenue_minor: int = 0
    returning_revenue_minor: int = 0
    gift_cards_sold_minor: int = 0
    gift_cards_used_minor: int = 0
    packages_sold: int = 0
    packages_minor: int = 0
    coupons: list[ReasonCount] = []
    # Each day of the period: bookings (not cancelled or expired) and what the attended earned.
    days: list[DayTotal] = []
    # The health insurance of the customers who came, each customer once.
    insurances: list[ReasonCount] = []
    # What came in by payment method: at the counter (with products) and "online".
    methods: list[CashMethodTotal] = []
    extras: ReportExtras | None = None


class ServiceCount(BaseModel):
    name: str
    bookings: int
    revenue_minor: int = 0


class ZoneTotal(BaseModel):
    name: str
    bookings: int
    revenue_minor: int


class Overrun(BaseModel):
    """How much longer than its time a service took, on average, where the team marked when
    visits started and finished (negative: shorter)."""

    name: str
    visits: int
    average_minutes: float


class ReportExtras(BaseModel):
    """More of the period, in their own block of the report."""

    # Online bookings: the average days between booking and the visit, and by stretches:
    # the same day, 1 to 2 days, 3 to 7 and more than 7.
    lead_days_average: float | None = None
    lead_buckets: list[int] = [0, 0, 0, 0]
    # Online bookings made at each hour of the day (0 to 23), business time.
    booked_at_hours: list[int] = [0] * 24
    # What's booked from now to 30 days ahead, and what it's worth.
    upcoming_bookings: int = 0
    upcoming_minor: int = 0
    # Cancellations by weekday of the visit, Monday first.
    cancels_by_weekday: list[int] = [0] * 7
    # The booking page opened, and the online bookings made, in the period.
    page_views: int = 0
    online_bookings: int = 0
    # Active services nobody booked in the period.
    unbooked_services: list[str] = []
    zones: list[ZoneTotal] = []
    # Bought on the page: gift cards and packages.
    online_gift_cards: int = 0
    online_gift_cards_minor: int = 0
    online_packages: int = 0
    # Waiting lists in the period: who asked and who got a message of a free time.
    waitlist_asked: int = 0
    waitlist_notified: int = 0
    # Customers whose first visit was in the period, and those who came again within 60 days.
    first_timers: int = 0
    back_within_60: int = 0
    # Customers who came once, more than 60 days ago, and never again (of the whole history).
    one_timers: int = 0
    # Bookings of the period that were moved at least once.
    moved: int = 0
    overruns: list[Overrun] = []
    # What reviews in the period said they liked most.
    praise: list[ReasonCount] = []
    online_tips_minor: int = 0


# Team and calendar


class StaffCreate(BaseModel):
    email: Email
    full_name: Name
    password: Password
    # Their own resource, so they can see their agenda.
    resource_id: int | None = None


class StaffRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    email: str
    full_name: str
    role: Role
    is_active: bool
    resource_id: int | None = None


class StaffUpdate(BaseModel):
    is_active: bool | None = None
    # A resource id links them to it; null unlinks them. Leaving it out keeps it.
    resource_id: int | None = None


class CalendarRead(BaseModel):
    # Subscribe to it from Google Calendar or the phone's calendar; anyone with it can read the
    # agenda, so it can be changed for a new one.
    url: str


# Sales: coupons, packages, gift cards


class CouponCreate(BaseModel):
    code: Annotated[str, StringConstraints(strip_whitespace=True, pattern=r"^[A-Za-z0-9-]{3,30}$")]
    kind: CouponKind
    value: int = Field(gt=0)
    service_ids: Annotated[list[int], Field(max_length=200)] = []
    max_uses: int | None = Field(default=None, gt=0)
    valid_until: date | None = None
    valid_from: date | None = None
    # For a percentage: the most it takes off; 0 is no cap.
    max_discount_minor: int = Field(default=0, ge=0)
    # How many times one customer can use it; 0 is no limit.
    max_uses_per_customer: int = Field(default=0, ge=0, le=100)
    once_per_customer: bool = False
    first_visit_only: bool = False
    min_price_minor: int = Field(default=0, ge=0)
    public: bool = False
    only_tag: Annotated[str, StringConstraints(strip_whitespace=True, max_length=30)] = ""
    weekdays: Annotated[list[Annotated[int, Field(ge=0, le=6)]], Field(max_length=7)] = []

    @model_validator(mode="after")
    def _percent_up_to_100(self) -> CouponCreate:
        if self.kind == CouponKind.PERCENT and self.value > 100:
            raise ValueError("a percentage is at most 100")
        return self


class CouponRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    code: str
    kind: CouponKind
    value: int
    service_ids: list[int]
    max_uses: int | None
    uses: int
    valid_until: date | None
    valid_from: date | None = None
    max_discount_minor: int = 0
    max_uses_per_customer: int = 0
    is_active: bool
    once_per_customer: bool = False
    first_visit_only: bool = False
    min_price_minor: int = 0
    weekdays: list[int] = []
    public: bool = False
    only_tag: str = ""


class ActiveUpdate(BaseModel):
    is_active: bool


class PackageCreate(BaseModel):
    name: ShortName
    service_ids: Annotated[list[int], Field(max_length=200)] = []
    sessions: int = Field(ge=1, le=500)
    price_minor: int = Field(ge=0)
    valid_days: int = Field(default=30, ge=1, le=730)


class PackageRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    service_ids: list[int]
    sessions: int
    price_minor: int
    valid_days: int
    is_active: bool


class PackageSale(BaseModel):
    package_id: int


class CustomerPackageRead(BaseModel):
    id: int
    package_id: int
    name: str
    sessions: int
    sessions_left: int
    expires_at: datetime


class GiftCardCreate(BaseModel):
    amount_minor: int = Field(gt=0)
    recipient: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""
    expires_at: date | None = None
    message: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] = ""
    # The services it pays for; empty is any.
    service_ids: Annotated[list[int], Field(max_length=200)] = []


class GiftCardRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    code: str
    amount_minor: int
    balance_minor: int
    recipient: str
    message: str = ""
    expires_at: date | None
    is_active: bool
    created_at: datetime
    service_ids: list[int] = []


# Extras and price rules


class ExtraCreate(BaseModel):
    name: ShortName
    price_minor: int = Field(ge=0)
    minutes: int = Field(default=0, ge=0, le=240)


class ExtraUpdate(BaseModel):
    name: ShortName | None = None
    price_minor: int | None = Field(default=None, ge=0)
    minutes: int | None = Field(default=None, ge=0, le=240)
    is_active: bool | None = None


class ExtraAdminRead(ExtraRead):
    service_id: int
    is_active: bool


class PriceRuleCreate(BaseModel):
    """A percentage up or down for bookings that start on these weekdays (Monday is 0) between
    two local times, e.g. -20 on Tuesday and Wednesday mornings."""

    name: ShortName
    service_id: int | None = None
    weekdays: Annotated[list[Annotated[int, Field(ge=0, le=6)]], Field(min_length=1, max_length=7)]
    starts: time
    ends: time
    percent: int = Field(ge=-90, le=200)

    @model_validator(mode="after")
    def _check(self) -> PriceRuleCreate:
        if self.percent == 0:
            raise ValueError("percent can't be 0")
        if self.starts >= self.ends:
            raise ValueError("starts must be before ends")
        self.weekdays = sorted(set(self.weekdays))
        return self


class PriceRuleRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    service_id: int | None
    weekdays: list[int]
    starts: time
    ends: time
    percent: int
    is_active: bool


# Receipts


class ReceiptLine(BaseModel):
    label: str
    amount_minor: int


class ReceiptPayment(BaseModel):
    paid_at: datetime
    amount_minor: int
    provider: str


class ReceiptRead(BaseModel):
    """A booking's receipt (comprobante): what it is, what it costs and what was paid. It's not
    an invoice; the business issues those itself."""

    number: str
    issued_at: datetime
    business_name: str
    business_address: str
    business_phone: str
    business_tax_id: str = ""
    # The tax the price includes (IVA), when the business sets one.
    tax_percent: float = 0
    tax_minor: int = 0
    # The booking's short code, to tell the business.
    code: str = ""
    customer_name: str
    customer_phone: str
    service_name: str
    resource_name: str
    starts_at: datetime
    ends_at: datetime
    timezone: str
    status: BookingStatus
    seats: int
    currency: str
    # The service, extras and what a price rule or a coupon changed, adding up to price_minor.
    lines: list[ReceiptLine]
    price_minor: int
    paid_online_minor: int
    gift_card_minor: int
    credit_minor: int = 0
    # Paid at the business (cash, transfer, card), tips aside.
    paid_here_minor: int = 0
    tips_minor: int = 0
    paid_with_package: bool
    # What's left to pay at the business.
    due_minor: int
    refund_due: bool
    payments: list[ReceiptPayment]


# Payments at the business and the day's cash


class CounterPaymentCreate(BaseModel):
    method: CounterMethod
    amount_minor: int = Field(ge=0)
    tip_minor: int = Field(default=0, ge=0)
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""
    # Half the tip goes to this other professional.
    tip_split_resource_id: int | None = None

    @model_validator(mode="after")
    def _something(self) -> CounterPaymentCreate:
        if self.amount_minor + self.tip_minor == 0:
            raise ValueError("nothing paid")
        return self


class CounterPaymentRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    booking_id: int
    resource_id: int
    method: CounterMethod
    amount_minor: int
    tip_minor: int
    note: str
    tip_split_resource_id: int | None = None
    created_at: datetime


class CashMethodTotal(BaseModel):
    method: str
    amount_minor: int
    tip_minor: int
    count: int


class CashResourceTotal(BaseModel):
    resource_id: int
    name: str
    amount_minor: int
    tip_minor: int


class ProductCreate(BaseModel):
    name: ShortName
    code: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    category: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    # Who the business buys it from; empty is none.
    supplier: Annotated[str, StringConstraints(strip_whitespace=True, max_length=80)] = ""
    supplier_phone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    price_minor: int = Field(ge=0)
    cost_minor: int = Field(default=0, ge=0)
    stock: int | None = Field(default=None, ge=0, le=1_000_000)
    online: bool = False


class ProductUpdate(BaseModel):
    """Leave a field out to keep it; `track_stock` false stops counting stock."""

    name: ShortName | None = None
    code: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] | None = None
    category: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] | None = None
    supplier: Annotated[str, StringConstraints(strip_whitespace=True, max_length=80)] | None = None
    supplier_phone: (
        Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] | None
    ) = None
    price_minor: int | None = Field(default=None, ge=0)
    cost_minor: int | None = Field(default=None, ge=0)
    stock: int | None = Field(default=None, ge=0, le=1_000_000)
    track_stock: bool | None = None
    is_active: bool | None = None
    low_stock_at: int | None = Field(default=None, ge=0, le=10_000)
    online: bool | None = None


class ProductRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    price_minor: int
    cost_minor: int = 0
    stock: int | None
    is_active: bool
    low_stock_at: int = 3
    code: str = ""
    category: str = ""
    supplier: str = ""
    supplier_phone: str = ""
    online: bool = False

    @computed_field  # type: ignore[prop-decorator]
    @property
    def low_stock(self) -> bool:
        """Stock is counted and at or under the warning level."""
        return self.stock is not None and self.low_stock_at > 0 and self.stock <= self.low_stock_at


class ProductSaleCreate(BaseModel):
    product_id: int
    quantity: int = Field(default=1, ge=1, le=1000)
    method: CounterMethod
    booking_id: int | None = None


class ProductSaleRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    product_id: int
    booking_id: int | None
    quantity: int
    unit_price_minor: int
    method: CounterMethod
    created_at: datetime


class ExpenseCreate(BaseModel):
    day: date
    category: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=40)]
    description: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""
    amount_minor: int = Field(gt=0)
    method: CounterMethod = CounterMethod.CASH
    fixed: bool = False


class ExpenseRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    day: date
    category: str
    description: str
    amount_minor: int
    method: CounterMethod
    fixed: bool = False


class FixedCopy(BaseModel):
    # Any day of the month to copy into; the fixed expenses come from the month before.
    month: date


class FixedCopied(BaseModel):
    copied: int
    # Already in that month with the same category, detail and amount.
    skipped: int


class CategoryTotal(BaseModel):
    category: str
    amount_minor: int


class ResultDay(BaseModel):
    day: date
    income_minor: int
    expenses_minor: int


class ResultsRead(BaseModel):
    """What came in and went out between two local dates, both included. Income is what was
    paid online, at the business and for products; tips go to the team and stay apart."""

    from_: date = Field(serialization_alias="from")
    to: date
    currency: str
    income_minor: int
    tips_minor: int
    expenses_minor: int
    net_minor: int
    categories: list[CategoryTotal]
    days: list[ResultDay]


class CashDayRead(BaseModel):
    """What came in on one local day: at the business by method, online, and by professional."""

    day: date
    currency: str
    counter_minor: int
    tips_minor: int
    online_minor: int
    # Products sold at the counter; they count in the methods too, not by professional.
    products_minor: int = 0
    total_minor: int
    methods: list[CashMethodTotal]
    resources: list[CashResourceTotal]
    payments: list[CounterPaymentRead]
    sales: list[ProductSaleRead] = []
    expenses_minor: int = 0
    # Income without tips, minus the day's expenses.
    net_minor: int = 0
    expenses: list[ExpenseRead] = []


# A day of the agenda


class DayNoteUpdate(BaseModel):
    # Empty takes the note down.
    body: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)]


class DayNoteRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    day: date
    body: str


class DayNotice(BaseModel):
    """A message to everyone booked on the day: "Vamos 20 minutos atrasados"."""

    body: Annotated[str, StringConstraints(strip_whitespace=True, min_length=5, max_length=500)]


class DayNoticeSent(BaseModel):
    recipients: int


class DayCancel(BaseModel):
    reason: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""
    # Also close the day, so nobody books it online again.
    close: bool = True


class DayCancelled(BaseModel):
    cancelled: int
    closed: bool


class DayReassign(BaseModel):
    from_resource_id: int
    to_resource_id: int
    # A message (simulated) to each customer whose booking moved.
    notify: bool = True


class DayReassigned(BaseModel):
    moved: int
    # Bookings that stayed: the other one doesn't do that service, is busy then or it's a class.
    kept: int


class CashCountUpdate(BaseModel):
    # The change left in the drawer when the day started.
    opening_minor: Annotated[int, Field(ge=0)] = 0
    counted_minor: Annotated[int, Field(ge=0)]
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""


class CashCountRead(BaseModel):
    """Cash expected in the drawer (the opening change, plus cash taken with its tips, plus
    products paid in cash, minus expenses paid in cash) and, once counted, what was there."""

    day: date
    currency: str
    opening_minor: int
    cash_in_minor: int
    cash_out_minor: int
    expected_minor: int
    counted_minor: int | None
    difference_minor: int | None
    note: str
    counted_at: datetime | None


class CustomerMerge(BaseModel):
    # The customer that stays; the one in the path goes.
    into_id: int


class DuplicatePair(BaseModel):
    keep_id: int
    keep_name: str
    other_id: int
    other_name: str
    # "phone" or "name": what they share.
    reason: str


class DayTotal(BaseModel):
    day: date
    bookings: int
    revenue_minor: int


class MonthTotals(BaseModel):
    month: date
    bookings: int
    completed: int
    revenue_minor: int
    expenses_minor: int
    # Customers the business got that month.
    new_customers: int = 0


class YearReportRead(BaseModel):
    year: int
    currency: str
    months: list[MonthTotals]


class GiftCardBalance(BaseModel):
    """What a gift card has left, for whoever has its code."""

    balance_minor: int
    amount_minor: int
    currency: str
    expires_at: date | None
    usable: bool
    recipient: str = ""
    message: str = ""


class ExpiringPackage(BaseModel):
    id: int
    customer_id: int
    customer_name: str
    customer_phone: str
    package_name: str
    sessions_left: int
    expires_at: datetime


class TagRename(BaseModel):
    # The tag as it's written now.
    tag: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=30)]
    # The new name; empty takes the tag off everyone.
    to: Annotated[str, StringConstraints(strip_whitespace=True, max_length=30)] = ""


class TagRenamed(BaseModel):
    customers: int


class BulkTag(BaseModel):
    """A tag for many customers at once (those a search showed)."""

    customer_ids: Annotated[list[int], Field(min_length=1, max_length=500)]
    tag: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=30)]


class CouponBatch(BaseModel):
    """Many one-use codes at once, PREFIX-XXXX, to hand out (a flyer, a raffle)."""

    prefix: Annotated[str, StringConstraints(strip_whitespace=True, pattern=r"^[A-Za-z0-9]{2,12}$")]
    count: int = Field(ge=1, le=100)
    kind: CouponKind
    value: int = Field(gt=0)
    valid_until: date | None = None

    @model_validator(mode="after")
    def _percent_up_to_100(self) -> CouponBatch:
        if self.kind == CouponKind.PERCENT and self.value > 100:
            raise ValueError("a percentage is at most 100")
        return self


class GiftCardCheck(BaseModel):
    code: Annotated[str, StringConstraints(strip_whitespace=True, min_length=4, max_length=30)]


class DayCompleted(BaseModel):
    completed: int


class PublicReviewsPage(BaseModel):
    rating_average: float | None
    rating_count: int
    reviews: list[PublicReviewRead]
    # Where the next page starts; null at the end.
    next_offset: int | None


class BulkPrice(BaseModel):
    # How much to raise (or, below 0, lower) the prices, in percent.
    percent: float = Field(ge=-90, le=500)
    # Only the services of that category; empty is all of them.
    category: Annotated[str, StringConstraints(strip_whitespace=True, max_length=60)] = ""
    # Round each new price to this many whole units (1, 10, 100, 500, 1000); 1 is none.
    round_to: Literal[1, 10, 100, 500, 1000] = 1
    # Change what each professional charges for those services too.
    include_professionals: bool = True


class BulkPriced(BaseModel):
    services: int
    professional_prices: int


class CheckIn(BaseModel):
    """A customer at the door, by the phone they booked with or their booking's code."""

    phone: Phone | None = None
    code: Annotated[str, StringConstraints(strip_whitespace=True, max_length=8)] = ""
    # A field people never see on the page; anything in it is a bot's.
    website: Annotated[str, StringConstraints(max_length=200)] = ""


class CheckedIn(BaseModel):
    first_name: str
    starts_at: datetime
    service_name: str
    resource_name: str


class UnpaidBooking(BaseModel):
    """An attended booking with part of its price still unpaid."""

    booking_id: int
    starts_at: datetime
    customer_id: int
    customer_name: str
    customer_phone: str
    service_name: str
    price_minor: int
    due_minor: int


class NoteChange(BaseModel):
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)]


class MessagesChoice(BaseModel):
    # True: no more messages from the business; false: messages again.
    off: bool


class OtherBookingRead(BaseModel):
    """Another upcoming booking of the same customer at the business, without its link."""

    service_name: str
    resource_name: str
    starts_at: datetime
    status: BookingStatus
    code: str


class RunningLate(BaseModel):
    minutes: int = Field(ge=5, le=120)


# Tanda 111: the page's shop, line, requests and quotes; the panel's tools for them.


class GiftCardBuy(BaseModel):
    amount_minor: int = Field(ge=100)
    buyer: CustomerIn
    recipient: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""
    message: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] = ""
    recipient_phone: Phone | None = None
    # When the code reaches them (simulated); none sends nothing to them.
    deliver_at: AwareDatetime | None = None


class GiftCardBought(BaseModel):
    """A gift card bought on the page (simulated payment): its code pays at the business."""

    code: str
    amount_minor: int
    recipient: str
    expires_at: datetime | None


class PackageBuy(BaseModel):
    buyer: CustomerIn
    # A present: the sessions go to this person instead of the buyer.
    gift_to: CustomerIn | None = None
    message: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] = ""


class PackageBought(BaseModel):
    """Sessions bought on the page (simulated payment): booking with that phone uses them."""

    name: str
    sessions_left: int
    expires_at: datetime


class OpenSpotRead(BaseModel):
    """A booking whose customer looks for people to join: what, when, how many and the code to
    ask the business about it."""

    service_name: str
    starts_at: datetime
    resource_name: str
    spots: int
    note: str
    code: str


class OpenSpotsChange(BaseModel):
    spots: int = Field(ge=0, le=10)
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""


class TimeRequestCreate(BaseModel):
    """Asking for a time on a day without choosing it; the business gives it."""

    service_id: int
    day: date
    part_of_day: Literal["", "morning", "afternoon", "evening"] = ""
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] = ""
    customer: CustomerIn
    website: Annotated[str, StringConstraints(max_length=200)] = ""


class TeamPhotoUpload(BaseModel):
    """A before or after picture of a visit, from the team."""

    kind: Literal["before", "after"]
    content_type: Literal["image/jpeg", "image/png", "image/webp"]
    data: Annotated[str, StringConstraints(max_length=2_800_000)]


class PhotoUpload(BaseModel):
    kind: Literal["reference", "transfer"]
    content_type: Literal["image/jpeg", "image/png", "image/webp"]
    # The picture in base64, at most 2 MB.
    data: Annotated[str, StringConstraints(max_length=2_800_000)]


class PhotoRead(BaseModel):
    id: int
    kind: str
    content_type: str
    created_at: datetime


class TipCreate(BaseModel):
    amount_minor: int = Field(ge=100)


class ClassTimeRead(BaseModel):
    """A time of a group class in the days ahead, with the places left."""

    service_id: int
    service_name: str
    resource_id: int
    resource_name: str
    starts_at: datetime
    seats_left: int
    price_minor: int


class ExploreRead(BaseModel):
    name: str
    slug: str
    kind: str
    city: str
    description: str
    cover_url: str
    brand_color: str


class QueueJoin(BaseModel):
    name: Name
    phone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    # Older people, pregnant women, people with a disability: attended first.
    preferential: bool = False
    website: Annotated[str, StringConstraints(max_length=200)] = ""


class QueueJoined(BaseModel):
    token: str
    position: int
    number: int = 0
    wait_minutes: int = 0


class QueuePlace(BaseModel):
    """Where someone is in the line: people ahead of them, and whether they were called."""

    business_name: str
    name: str
    status: str
    ahead: int
    called_at: datetime | None
    number: int = 0
    preferential: bool = False
    # About how long until their turn, from the people ahead.
    wait_minutes: int = 0


class QueueEntryRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    phone: str
    status: str
    called_at: datetime | None
    created_at: datetime
    preferential: bool = False
    number: int = 0
    sort_key: int = 0
    customer_id: int | None = None


class QuoteItem(BaseModel):
    service_id: int | None = None
    name: ShortText
    price_minor: int = Field(ge=0)


class PriceQuoteCreate(BaseModel):
    customer_name: Name
    phone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    items: Annotated[list[QuoteItem], Field(min_length=1, max_length=20)]
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] = ""
    valid_until: date | None = None


class PriceQuoteRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    code: str
    customer_name: str
    phone: str
    items: list[QuoteItem]
    note: str
    valid_until: date | None
    created_at: datetime

    @computed_field  # type: ignore[prop-decorator]
    @property
    def total_minor(self) -> int:
        return sum(item.price_minor for item in self.items)


class PublicQuoteRead(BaseModel):
    business_name: str
    business_slug: str
    customer_name: str
    items: list[QuoteItem]
    total_minor: int
    note: str
    valid_until: date | None
    currency: str


class StaffMessageRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    kind: str
    to: str
    body: str
    created_at: datetime


class SentCount(BaseModel):
    sent: int


class DayPick(BaseModel):
    day: date


class EraseInactive(BaseModel):
    # Customers with no booking in this many months, and none ahead.
    months: int = Field(ge=6, le=120)


class ClockEntryRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    user_id: int
    in_at: datetime
    out_at: datetime | None


class ClockPersonRead(BaseModel):
    user_id: int
    full_name: str
    minutes: int
    working: bool


class ClockMonthRead(BaseModel):
    people: list[ClockPersonRead]
    entries: list[ClockEntryRead]


class PaymentReassign(BaseModel):
    resource_id: int


class ServicesImported(BaseModel):
    created: int
    skipped: int


class AnniversaryRead(BaseModel):
    customer_id: int
    full_name: str
    phone: str
    first_visit: date
    accepts_marketing: bool


# Tanda 112: memberships, fees, supplies, files, links and the owner's reports


class PlanCreate(BaseModel):
    name: ShortName
    description: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] = ""
    price_minor: int = Field(ge=0)
    discount_percent: int = Field(default=0, ge=0, le=100)
    included_per_month: int = Field(default=0, ge=0, le=60)
    online: bool = False


class PlanUpdate(BaseModel):
    name: ShortName | None = None
    description: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] | None = (
        None
    )
    price_minor: int | None = Field(default=None, ge=0)
    discount_percent: int | None = Field(default=None, ge=0, le=100)
    included_per_month: int | None = Field(default=None, ge=0, le=60)
    online: bool | None = None
    is_active: bool | None = None


class PlanRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    description: str
    price_minor: int
    discount_percent: int
    included_per_month: int
    online: bool
    is_active: bool


class PublicPlan(BaseModel):
    id: int
    name: str
    description: str
    price_minor: int
    discount_percent: int
    included_per_month: int
    currency: str


class PlanJoin(BaseModel):
    customer: CustomerIn
    website: Annotated[str, StringConstraints(max_length=200)] = ""


class PlanJoined(BaseModel):
    plan_name: str
    renews_on: date
    # The payment is simulated: nothing was charged.
    simulated: bool = True


class MembershipCreate(BaseModel):
    customer_id: int
    plan_id: int
    # How the first month was paid at the counter; none records no payment.
    method: CounterMethod | None = None
    started_on: date | None = None


class MembershipRead(BaseModel):
    id: int
    customer_id: int
    customer_name: str
    plan_id: int
    plan_name: str
    price_minor: int
    started_on: date
    renews_on: date
    paused: bool
    ended: bool
    included_left: int
    partner_id: int | None = None
    partner_name: str = ""


class ChargeRead(BaseModel):
    id: int
    customer_id: int
    customer_name: str
    booking_id: int | None
    resource_id: int | None
    kind: str
    amount_minor: int
    staff_minor: int
    paid_at: datetime | None
    waived_at: datetime | None
    created_at: datetime


class ChargePay(BaseModel):
    method: CounterMethod


class NamedAmount(BaseModel):
    name: str
    amount_minor: int
    count: int = 0


class ChargeReport(BaseModel):
    generated_minor: int
    paid_minor: int
    pending_minor: int
    waived_minor: int
    count: int
    # The professionals' part of what was paid, by professional.
    staff: list[NamedAmount]


class OtherIncomeRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    customer_id: int | None
    kind: str
    amount_minor: int
    method: CounterMethod
    note: str
    created_at: datetime


class SupplyItem(BaseModel):
    product_id: int
    quantity: int = Field(default=1, ge=1, le=1000)


class SupplyRead(BaseModel):
    product_id: int
    name: str
    quantity: int
    cost_minor: int


class SuppliesReplace(BaseModel):
    items: Annotated[list[SupplyItem], Field(max_length=20)]


class MarginRow(BaseModel):
    service_id: int
    name: str
    price_minor: int
    supplies_minor: int
    margin_minor: int


class ShoppingRow(BaseModel):
    product_id: int
    name: str
    stock: int
    low_stock_at: int
    suggested: int
    supplier: str
    supplier_phone: str


class FormulaCreate(BaseModel):
    text: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=500)]


class FormulaRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    text: str
    created_at: datetime


class FileUpload(BaseModel):
    name: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]
    content_type: Literal["image/jpeg", "image/png", "image/webp", "application/pdf"]
    # The file in base64, at most 2 MB.
    data: Annotated[str, StringConstraints(max_length=2_800_000)]


class FileRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    content_type: str
    created_at: datetime


class CustomerClub(BaseModel):
    """What the customer's card shows of their membership, debt, formulas and files."""

    membership: MembershipRead | None
    debt_minor: int
    charges: list[ChargeRead]
    formulas: list[FormulaRead]
    files: list[FileRead]


class ClubFlags(BaseModel):
    """For the agenda: customers with a membership, and what each one owes."""

    members: list[int]
    debts: dict[int, int]


class LinkCreate(BaseModel):
    label: Annotated[str, StringConstraints(strip_whitespace=True, max_length=80)] = ""
    service_id: int | None = None


class LinkRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    code: str
    label: str
    service_id: int | None
    used_at: datetime | None
    booking_id: int | None
    created_at: datetime


class PublicLink(BaseModel):
    business_slug: str
    service_id: int | None
    label: str
    used: bool


class FoundSlot(BaseModel):
    starts_at: datetime
    resource_id: int
    resource_name: str


class QueueAdd(BaseModel):
    name: Name
    phone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    preferential: bool = False


class QueueReport(BaseModel):
    joined: int
    attended: int
    left: int
    preferential: int
    # Minutes between joining and being called, on average.
    average_wait_minutes: float | None


class FreeNow(BaseModel):
    resource_id: int
    name: str
    # When their next booking starts today; None has none.
    next_at: datetime | None


class DayRestClose(BaseModel):
    reason: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""


class ResourceNotice(BaseModel):
    resource_id: int
    body: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=500)]


class AtRiskRow(BaseModel):
    customer_id: int
    name: str
    phone: str
    last_visit: date
    days_since: int
    usual_days: int
    visits: int
    # What they spend on average per visit: what's at stake if they don't come back.
    average_minor: int


class AtRiskReport(BaseModel):
    customers: list[AtRiskRow]
    revenue_at_risk_minor: int


class RateRow(BaseModel):
    label: str
    total: int
    missed: int
    rate: float


class HourAmount(BaseModel):
    hour: int
    amount_minor: int
    count: int


class WeekdayHours(BaseModel):
    weekday: int
    free_hours: float
    booked_hours: float


class TeamPayRow(BaseModel):
    resource_id: int
    name: str
    hours_worked: float
    hourly_pay_minor: int
    chair_rent_minor: int
    revenue_minor: int
    revenue_per_hour_minor: int | None
    fees_minor: int


class MonthOutlook(BaseModel):
    """The month so far and what's ahead: break-even against the expenses and what's booked."""

    month: date
    earned_minor: int
    booked_ahead_minor: int
    expenses_minor: int
    fixed_expenses_minor: int
    # What's still missing to cover the expenses; 0 already covers them.
    to_break_even_minor: int
    projected_minor: int
    members: int
    members_monthly_minor: int


class PopularHour(BaseModel):
    weekday: int
    hours: list[int]


class NextFree(BaseModel):
    resource_id: int
    name: str
    starts_at: datetime | None


class OnTheWay(BaseModel):
    pass


class ContactChoice(BaseModel):
    contact_preference: Literal["", "whatsapp", "llamada", "email", "sms"]


class MyData(BaseModel):
    """Everything the business keeps about the customer, for them to download."""

    business_name: str
    full_name: str
    phone: str
    email: str | None
    bookings: list[dict[str, object]]
    debt_minor: int
    membership: str


# Tanda 121

Words = Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)]
Title = Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]


class ServicePrefIn(BaseModel):
    """A service's length or price for one customer; both empty removes it."""

    duration_minutes: int | None = Field(default=None, ge=5, le=720)
    price_minor: int | None = Field(default=None, ge=0)
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""


class ServicePrefRead(BaseModel):
    service_id: int
    service_name: str
    customer_id: int
    customer_name: str
    duration_minutes: int | None
    price_minor: int | None
    list_duration_minutes: int
    list_price_minor: int
    note: str


class FamilyMember(BaseModel):
    id: int
    full_name: str
    phone: str


class FamilyLink(BaseModel):
    # The customer who looks after this one; none unlinks.
    family_of_id: int | None = None


class CustomerExtrasRead(BaseModel):
    """A customer's family, level, own prices and payment links."""

    family_of: FamilyMember | None = None
    family: list[FamilyMember] = []
    tier: str = ""
    tier_percent: int = 0
    year_spent_minor: int = 0
    prefs: list[ServicePrefRead] = []
    pay_links: list[PayLinkRead] = []


class PollOptionIn(BaseModel):
    starts_at: AwareDatetime
    minutes: int = Field(default=60, ge=5, le=720)
    # Places at that time; 0 is no limit.
    cap: int = Field(default=0, ge=0, le=500)


class PollCreate(BaseModel):
    title: Title
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] = ""
    options: Annotated[list[PollOptionIn], Field(min_length=2, max_length=10)]
    closes_at: AwareDatetime | None = None
    resource_id: int | None = None


class PollOptionRead(BaseModel):
    starts_at: datetime
    minutes: int
    cap: int
    yes: int
    maybe: int
    names: list[str] = []
    full: bool = False


class PollVoteRead(BaseModel):
    name: str
    phone: str
    picks: list[int]
    maybes: list[int]
    none_fit: bool
    comment: str
    created_at: datetime


class PollRead(BaseModel):
    id: int
    code: str
    title: str
    note: str
    options: list[PollOptionRead]
    closes_at: datetime | None
    closed: bool
    chosen: int | None
    votes: int
    none_fit: int
    created_at: datetime
    url: str = ""
    share_text: str = ""
    voters: list[PollVoteRead] = []


class PublicPollRead(BaseModel):
    business_name: str
    title: str
    note: str
    options: list[PollOptionRead]
    closed: bool
    chosen: int | None
    closes_at: datetime | None
    timezone: str


class PollPick(BaseModel):
    i: int = Field(ge=0, le=9)
    maybe: bool = False


class PollVoteIn(BaseModel):
    customer: CustomerIn
    picks: Annotated[list[PollPick], Field(max_length=10)] = []
    none_fit: bool = False
    comment: Annotated[str, StringConstraints(strip_whitespace=True, max_length=300)] = ""


class PollClose(BaseModel):
    chosen: int = Field(ge=0, le=9)
    # Keep the professional's time taken in the agenda at that time.
    block: bool = True
    tell_voters: bool = True


class PollClosed(BaseModel):
    poll: PollRead
    told: int
    blocked: bool


class OrderLineIn(BaseModel):
    product_id: int
    quantity: int = Field(ge=1, le=100000)
    cost_minor: int | None = Field(default=None, ge=0)


class PurchaseOrderIn(BaseModel):
    supplier: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""
    supplier_phone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=32)] = ""
    note: Words = ""
    lines: Annotated[list[OrderLineIn], Field(min_length=1, max_length=100)]


class OrderLineRead(BaseModel):
    product_id: int
    product_name: str
    quantity: int
    cost_minor: int | None


class PurchaseOrderRead(BaseModel):
    id: int
    supplier: str
    supplier_phone: str
    note: str
    lines: list[OrderLineRead]
    total_minor: int
    sent_at: datetime | None
    received_at: datetime | None
    created_at: datetime
    message: str
    late: bool = False


class StockAdjust(BaseModel):
    """Either a change (+/-) or the quantity counted on the shelf."""

    change: int | None = Field(default=None, ge=-100000, le=100000)
    counted: int | None = Field(default=None, ge=0, le=1000000)
    reason: Literal["loss", "breakage", "internal", "count", "other"] = "other"
    note: Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)] = ""


class StockMoveRead(BaseModel):
    id: int
    product_id: int
    product_name: str
    change: int
    reason: str
    note: str
    cost_minor: int
    by: str
    created_at: datetime


class StockReportRead(BaseModel):
    currency: str
    units: int
    value_cost_minor: int
    value_sale_minor: int
    losses_minor: int
    losses: list[StockMoveRead]
    idle: list[str]
    late_orders: int


class ProductImport(BaseModel):
    csv: Annotated[str, StringConstraints(max_length=2_000_000)]


class ProductImportRead(BaseModel):
    created: int
    updated: int
    skipped: list[str]


class RevenueByDay(BaseModel):
    weekday: int
    bookings: int
    revenue_minor: int


class RetentionMonth(BaseModel):
    month: str
    new: int
    back: int


class TeamRank(BaseModel):
    resource_id: int
    name: str
    revenue_minor: int
    bookings: int
    rating: float | None
    rebook_percent: int | None


class ReasonTotal(BaseModel):
    reason: str
    count: int


class CampaignResult(BaseModel):
    id: int
    body: str
    sent_at: datetime
    recipients: int
    booked: int


class GiftCardSoon(BaseModel):
    code: str
    recipient: str
    balance_minor: int
    expires_at: date


class NpsRead(BaseModel):
    answers: int
    promoters: int
    passives: int
    detractors: int
    score: int | None


class MoreReportsRead(BaseModel):
    currency: str
    gift_card_balance_minor: int
    gift_cards_open: int
    gift_cards_expiring: list[GiftCardSoon]
    retention: list[RetentionMonth]
    by_weekday: list[RevenueByDay]
    ticket_new_minor: int | None
    ticket_returning_minor: int | None
    team: list[TeamRank]
    incomplete_customers: int
    cancel_reasons: list[ReasonTotal]
    campaigns: list[CampaignResult]
    nps: NpsRead


class IncompleteCustomer(BaseModel):
    id: int
    full_name: str
    phone: str
    missing: list[str]


class SegmentIn(BaseModel):
    name: ShortName
    tag: Tag | None = None
    inactive_days: int | None = Field(default=None, ge=7, le=3650)


class SegmentRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    tag: str
    inactive_days: int
    recipients: int = 0


class TemplateIn(BaseModel):
    name: ShortName
    body: Annotated[str, StringConstraints(strip_whitespace=True, min_length=5, max_length=500)]


class TemplateRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    body: str


class PayLinkIn(BaseModel):
    concept: Title
    amount_minor: int = Field(ge=100)
    customer_id: int | None = None
    expires_on: date | None = None


class PayLinkRead(BaseModel):
    id: int
    code: str
    concept: str
    amount_minor: int
    currency: str
    customer_id: int | None
    customer_name: str
    expires_at: datetime | None
    paid_at: datetime | None
    paid_by: str
    status: str
    url: str
    share_text: str
    created_at: datetime


class PublicPayLinkRead(BaseModel):
    business_name: str
    concept: str
    amount_minor: int
    currency: str
    status: str
    paid_at: datetime | None


class PayLinkPay(BaseModel):
    full_name: Name


class PartialRefund(BaseModel):
    amount_minor: int = Field(ge=1)


class ChecklistItemIn(BaseModel):
    text: Title
    part: Literal["open", "close"] = "open"


class ChecklistItemRead(BaseModel):
    id: int
    text: str
    part: str
    done: bool
    by: str
    done_at: datetime | None


class ChecklistTickIn(BaseModel):
    day: date
    done: bool


class ChecklistDay(BaseModel):
    day: date
    done: int
    total: int


class HoursCopy(BaseModel):
    to: Annotated[list[int], Field(min_length=1, max_length=50)]


class HistoryEntry(BaseModel):
    at: datetime
    what: str
    who: str


class BudgetLine(BaseModel):
    category: str
    budget_minor: int
    spent_minor: int
    over: bool


class BudgetRead(BaseModel):
    month: str
    lines: list[BudgetLine]


class MessagePreview(BaseModel):
    kind: str
    label: str
    body: str


class SearchHit(BaseModel):
    kind: Literal["customer", "booking", "service", "product", "resource"]
    id: int
    title: str
    detail: str
    at: datetime | None = None


class TentativeConfirm(BaseModel):
    pass


CustomerExtrasRead.model_rebuild()


# Tanda 122

Words200 = Annotated[str, StringConstraints(strip_whitespace=True, max_length=200)]


class LocationIn(BaseModel):
    name: ShortName
    address: Words200 = ""
    phone: Annotated[str, StringConstraints(strip_whitespace=True, max_length=40)] = ""
    note: Words200 = ""
    sort_order: int = Field(default=0, ge=0, le=1000)
    is_active: bool = True


class ResourceLocation(BaseModel):
    location_id: int | None = None


class PointEntryRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    change: int
    reason: str
    note: str
    by: str
    booking_id: int | None
    created_at: datetime


class PointsRead(BaseModel):
    points: int
    value_minor: int
    can_redeem: bool
    entries: list[PointEntryRead] = []


class PointsAdjust(BaseModel):
    change: int = Field(ge=-1000000, le=1000000)
    note: Words200 = ""


class PointsRedeem(BaseModel):
    # None uses them all.
    points: int | None = Field(default=None, ge=1)


class PointsHolder(BaseModel):
    customer_id: int
    name: str
    points: int


class PointsReportRead(BaseModel):
    currency: str
    outstanding: int
    outstanding_minor: int
    earned: int
    redeemed: int
    expired: int
    top: list[PointsHolder]


class ReferrerRead(BaseModel):
    customer_id: int
    name: str
    friends: int
    first_visits: int
    rewards_minor: int


class ApiKeyIn(BaseModel):
    name: ShortName


class ApiKeyRead(BaseModel):
    id: int
    name: str
    prefix: str
    last_used_at: datetime | None
    revoked_at: datetime | None
    created_at: datetime
    # Only when it's made: the whole key, never shown again.
    key: str = ""


WEBHOOK_EVENTS = (
    "booking.created",
    "booking.cancelled",
    "booking.completed",
    "booking.no_show",
    "booking.moved",
    "deposit.paid",
)
WebhookEvent = Literal[
    "booking.created",
    "booking.cancelled",
    "booking.completed",
    "booking.no_show",
    "booking.moved",
    "deposit.paid",
]


class WebhookIn(BaseModel):
    url: Annotated[
        str, StringConstraints(strip_whitespace=True, pattern=r"^https://\S+$", max_length=300)
    ]
    events: Annotated[list[WebhookEvent], Field(min_length=1, max_length=6)]
    is_active: bool = True


class WebhookRead(BaseModel):
    id: int
    url: str
    events: list[str]
    secret: str
    is_active: bool
    created_at: datetime
    deliveries: int = 0


class WebhookDeliveryRead(BaseModel):
    id: int
    event: str
    payload: dict[str, Any]
    signature: str
    created_at: datetime


class EmbedRead(BaseModel):
    url: str
    iframe: str
    button: str


class PortalAsk(BaseModel):
    phone: Phone


class PortalAsked(BaseModel):
    sent: bool
    # Only in the demo and in tests: the code itself, since no message really goes out.
    demo_code: str = ""


class PortalEnter(BaseModel):
    phone: Phone
    code: Annotated[str, StringConstraints(strip_whitespace=True, min_length=4, max_length=8)]


class PortalSessionRead(BaseModel):
    token: str


class PortalBooking(BaseModel):
    service_name: str
    resource_name: str
    starts_at: datetime
    status: str
    price_minor: int
    location_name: str = ""


class PortalRead(BaseModel):
    business_name: str
    currency: str
    full_name: str
    phone: str
    email: str
    contact_preference: str = ""
    upcoming: list[PortalBooking]
    past: list[PortalBooking]
    points: int
    point_value_minor: int
    can_redeem: bool
    credit_minor: int
    referral_code: str
    friends: int
    gift_cards: list[str] = []
    packages: list[str] = []


class PortalUpdate(BaseModel):
    email: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] | None = None
    contact_preference: Literal["", "whatsapp", "llamada", "email", "sms"] | None = None


class AnswerCount(BaseModel):
    service_name: str
    question: str
    answer: str
    count: int


# Tanda 123

AUTOMATION_TRIGGERS = (
    "booking.created",
    "booking.completed",
    "booking.no_show",
    "booking.cancelled",
    "first_visit",
)
AutomationTrigger = Literal[
    "booking.created", "booking.completed", "booking.no_show", "booking.cancelled", "first_visit"
]


class AutomationIn(BaseModel):
    name: ShortName
    trigger: AutomationTrigger
    service_id: int | None = None
    delay_hours: int = Field(default=0, ge=0, le=720)
    message: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] = ""
    add_tag: Annotated[str, StringConstraints(strip_whitespace=True, max_length=30)] = ""
    give_points: int = Field(default=0, ge=0, le=10000)
    is_active: bool = True


class AutomationRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    trigger: str
    service_id: int | None
    delay_hours: int
    message: str
    add_tag: str
    give_points: int
    is_active: bool
    runs: int
    last_run_at: datetime | None


FormFields = Annotated[list[Question], Field(min_length=1, max_length=30)]


class IntakeFormIn(BaseModel):
    name: ShortName
    intro: Annotated[str, StringConstraints(strip_whitespace=True, max_length=500)] = ""
    fields: FormFields
    service_ids: Annotated[list[int], Field(max_length=100)] = []
    every_days: int = Field(default=0, ge=0, le=3650)
    ask_name: bool = False
    is_active: bool = True


class IntakeFormRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    name: str
    intro: str
    fields: list[Question]
    service_ids: list[int]
    every_days: int
    ask_name: bool
    is_active: bool
    sent: int = 0
    filled: int = 0


class FormSend(BaseModel):
    customer_id: int
    booking_id: int | None = None


class FormRequestRead(BaseModel):
    id: int
    form_id: int
    form_name: str
    customer_id: int
    customer_name: str
    booking_id: int | None
    url: str
    answers: list[dict[str, str]]
    signed_name: str
    done_at: datetime | None
    created_at: datetime


class PublicFormRead(BaseModel):
    business_name: str
    business_slug: str
    form_name: str
    intro: str
    fields: list[Question]
    ask_name: bool
    customer_name: str
    done: bool


class PublicFormFill(BaseModel):
    answers: Annotated[
        list[Annotated[str, StringConstraints(max_length=300)]], Field(max_length=30)
    ]
    signed_name: Annotated[str, StringConstraints(strip_whitespace=True, max_length=120)] = ""


# Tanda 125


class ComboIn(BaseModel):
    """A service made of 2 to 5 others, one after the other, with a discount."""

    name: Annotated[str, StringConstraints(strip_whitespace=True, max_length=80)] = ""
    service_ids: Annotated[list[int], Field(min_length=2, max_length=5)]
    discount_percent: int = Field(default=0, ge=0, le=50)


class PriceScheduleIn(BulkPrice):
    """A raise of prices that applies by itself on a day."""

    apply_on: date


class PriceScheduleRead(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    percent: float
    category: str
    round_to: int
    include_professionals: bool
    apply_on: date
    applied_at: datetime | None


class DelayIn(BaseModel):
    """How late the team is running today; 0 is on time again. `tell` messages today's
    customers still to come (simulated)."""

    minutes: int = Field(ge=0, le=240)
    tell: bool = False


class DelayRead(BaseModel):
    minutes: int
    told: int = 0
