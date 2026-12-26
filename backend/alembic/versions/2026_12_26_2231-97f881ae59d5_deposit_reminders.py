"""deposit reminders

Revision ID: 97f881ae59d5
Revises: 30dc272ea873
Create Date: 2026-12-26 22:31:45.552753

"""

from collections.abc import Sequence

from alembic import op

KINDS_BEFORE = (
    "booked",
    "requested",
    "confirmed",
    "deposit_requested",
    "reminder",
    "moved",
    "cancelled",
    "rejected",
    "waitlist",
    "review_request",
    "loyalty",
    "campaign",
    "rebook",
    "birthday",
)
KINDS_AFTER = (*KINDS_BEFORE, "deposit_reminder")


def _kinds_check(kinds: tuple[str, ...]) -> str:
    return "kind IN (" + ", ".join(f"'{kind}'" for kind in kinds) + ")"


# revision identifiers, used by Alembic.
revision: str = "97f881ae59d5"
down_revision: str | Sequence[str] | None = "30dc272ea873"
branch_labels: str | Sequence[str] | None = None
depends_on: str | Sequence[str] | None = None


def upgrade() -> None:
    """Upgrade schema."""
    op.drop_constraint("notificationkind", "notifications", type_="check")
    op.create_check_constraint("notificationkind", "notifications", _kinds_check(KINDS_AFTER))


def downgrade() -> None:
    """Downgrade schema."""
    op.execute("DELETE FROM notifications WHERE kind = 'deposit_reminder'")
    op.drop_constraint("notificationkind", "notifications", type_="check")
    op.create_check_constraint("notificationkind", "notifications", _kinds_check(KINDS_BEFORE))
