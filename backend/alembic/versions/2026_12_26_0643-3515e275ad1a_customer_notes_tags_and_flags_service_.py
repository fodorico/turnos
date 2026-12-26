"""customer notes, tags and flags; service questions; booking answers

Revision ID: 3515e275ad1a
Revises: 09c6a0362438
Create Date: 2026-12-26 06:43:24.268311

"""

from collections.abc import Sequence
from typing import Any

import sqlalchemy as sa
from alembic import op
from sqlalchemy.dialects import postgresql

# revision identifiers, used by Alembic.
revision: str = "3515e275ad1a"
down_revision: str | Sequence[str] | None = "09c6a0362438"
branch_labels: str | Sequence[str] | None = None
depends_on: str | Sequence[str] | None = None


def upgrade() -> None:
    """Upgrade schema."""
    columns: list[tuple[str, sa.Column[Any]]] = [
        ("bookings", sa.Column("answers", postgresql.JSONB(), server_default="[]")),
        ("customers", sa.Column("notes", sa.String(length=1000), server_default="")),
        (
            "customers",
            sa.Column("tags", postgresql.ARRAY(sa.String(length=30)), server_default="{}"),
        ),
        ("customers", sa.Column("blocked", sa.Boolean(), server_default=sa.false())),
        ("customers", sa.Column("trusted", sa.Boolean(), server_default=sa.false())),
        ("services", sa.Column("questions", postgresql.JSONB(), server_default="[]")),
    ]
    for table, column in columns:
        column.nullable = False
        op.add_column(table, column)
        # Existing rows got the default; from now on the application sets the value.
        op.alter_column(table, column.name, server_default=None)


def downgrade() -> None:
    """Downgrade schema."""
    op.drop_column("services", "questions")
    for name in ("trusted", "blocked", "tags", "notes"):
        op.drop_column("customers", name)
    op.drop_column("bookings", "answers")
