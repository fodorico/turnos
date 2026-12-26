"""business profile, approval, closures and extra time

Revision ID: 09c6a0362438
Revises: fe468dd42035
Create Date: 2026-12-26 06:31:11.050365

"""

from collections.abc import Sequence

import sqlalchemy as sa
from alembic import op

# revision identifiers, used by Alembic.
revision: str = "09c6a0362438"
down_revision: str | Sequence[str] | None = "fe468dd42035"
branch_labels: str | Sequence[str] | None = None
depends_on: str | Sequence[str] | None = None


ACTIVE_BEFORE = "status IN ('pending_deposit', 'confirmed')"
ACTIVE_AFTER = "status IN ('pending_approval', 'pending_deposit', 'confirmed')"
STATUSES_BEFORE = ["pending_deposit", "confirmed", "cancelled", "expired", "completed", "no_show"]
STATUSES_AFTER = ["pending_approval", *STATUSES_BEFORE]


def _status_check(statuses: list[str]) -> str:
    return "status IN (" + ", ".join(f"'{value}'" for value in statuses) + ")"


def upgrade() -> None:
    """Upgrade schema."""
    op.create_table(
        "closures",
        sa.Column("id", sa.Integer(), nullable=False),
        sa.Column("business_id", sa.Integer(), nullable=False),
        sa.Column("starts_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("ends_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("reason", sa.String(length=120), nullable=False),
        sa.CheckConstraint("starts_at < ends_at", name="starts_before_ends"),
        sa.ForeignKeyConstraint(["business_id"], ["businesses.id"], ondelete="CASCADE"),
        sa.PrimaryKeyConstraint("id"),
    )
    op.create_index(op.f("ix_closures_business_id"), "closures", ["business_id"], unique=False)
    for name, length in (
        ("description", 500),
        ("address", 200),
        ("phone", 32),
        ("whatsapp", 32),
        ("instagram", 60),
    ):
        op.add_column(
            "businesses",
            sa.Column(name, sa.String(length=length), nullable=False, server_default=""),
        )
        op.alter_column("businesses", name, server_default=None)
    op.add_column(
        "businesses",
        sa.Column("requires_approval", sa.Boolean(), nullable=False, server_default=sa.false()),
    )
    op.alter_column("businesses", "requires_approval", server_default=None)
    op.add_column(
        "services", sa.Column("buffer_minutes", sa.Integer(), nullable=False, server_default="0")
    )
    op.alter_column("services", "buffer_minutes", server_default=None)
    op.create_check_constraint("buffer_not_negative", "services", "buffer_minutes >= 0")

    # Bookings block their resource until blocked_until (the end plus the service's extra time).
    op.add_column("bookings", sa.Column("blocked_until", sa.DateTime(timezone=True)))
    op.execute("UPDATE bookings SET blocked_until = ends_at")
    op.alter_column("bookings", "blocked_until", nullable=False)
    op.create_check_constraint("blocked_after_end", "bookings", "ends_at <= blocked_until")
    op.drop_constraint("bookingstatus", "bookings", type_="check")
    op.create_check_constraint("bookingstatus", "bookings", _status_check(STATUSES_AFTER))
    op.execute("ALTER TABLE bookings DROP CONSTRAINT ex_bookings_no_overlap")
    op.execute(
        "ALTER TABLE bookings ADD CONSTRAINT ex_bookings_no_overlap EXCLUDE USING gist "
        f"(resource_id WITH =, tstzrange(starts_at, blocked_until) WITH &&) WHERE ({ACTIVE_AFTER})"
    )


def downgrade() -> None:
    """Downgrade schema."""
    op.execute("ALTER TABLE bookings DROP CONSTRAINT ex_bookings_no_overlap")
    op.execute("UPDATE bookings SET status = 'cancelled' WHERE status = 'pending_approval'")
    op.drop_constraint("bookingstatus", "bookings", type_="check")
    op.create_check_constraint("bookingstatus", "bookings", _status_check(STATUSES_BEFORE))
    op.execute(
        "ALTER TABLE bookings ADD CONSTRAINT ex_bookings_no_overlap EXCLUDE USING gist "
        f"(resource_id WITH =, tstzrange(starts_at, ends_at) WITH &&) WHERE ({ACTIVE_BEFORE})"
    )
    op.drop_constraint("blocked_after_end", "bookings", type_="check")
    op.drop_column("bookings", "blocked_until")
    op.drop_constraint("buffer_not_negative", "services", type_="check")
    op.drop_column("services", "buffer_minutes")
    for name in ("requires_approval", "instagram", "whatsapp", "phone", "address", "description"):
        op.drop_column("businesses", name)
    op.drop_index(op.f("ix_closures_business_id"), table_name="closures")
    op.drop_table("closures")
