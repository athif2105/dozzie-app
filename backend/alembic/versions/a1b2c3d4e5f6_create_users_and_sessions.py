"""create users and sessions tables

Revision ID: a1b2c3d4e5f6
Revises:
Create Date: 2026-12-01
"""
from typing import Sequence, Union

import sqlalchemy as sa
from sqlalchemy.dialects import postgresql
from alembic import op

revision: str = "a1b2c3d4e5f6"
down_revision: Union[str, None] = None
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        "users",
        sa.Column("id",           postgresql.UUID(as_uuid=True), nullable=False),
        sa.Column("google_sub",   sa.String(),                   nullable=False),
        sa.Column("display_name", sa.String(),                   nullable=False),
        sa.Column("email",        sa.String(),                   nullable=False),
        sa.Column("photo_url",    sa.String(),                   nullable=True),
        sa.Column("created_at",   sa.DateTime(timezone=True),
                  server_default=sa.text("now()"),               nullable=False),
        sa.PrimaryKeyConstraint("id"),
        sa.UniqueConstraint("google_sub"),
    )
    op.create_index("ix_users_google_sub", "users", ["google_sub"])

    op.create_table(
        "sessions",
        sa.Column("id",         postgresql.UUID(as_uuid=True), nullable=False),
        sa.Column("user_id",    postgresql.UUID(as_uuid=True), nullable=False),
        sa.Column("token_hash", sa.String(),                   nullable=False),
        sa.Column("expires_at", sa.DateTime(timezone=True),   nullable=False),
        sa.Column("revoked",    sa.Boolean(),                  nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True),
                  server_default=sa.text("now()"),             nullable=False),
        sa.ForeignKeyConstraint(["user_id"], ["users.id"], ondelete="CASCADE"),
        sa.PrimaryKeyConstraint("id"),
        sa.UniqueConstraint("token_hash"),
    )
    op.create_index("ix_sessions_user_id", "sessions", ["user_id"])


def downgrade() -> None:
    op.drop_index("ix_sessions_user_id", table_name="sessions")
    op.drop_table("sessions")
    op.drop_index("ix_users_google_sub", table_name="users")
    op.drop_table("users")
