from uuid import uuid4

from sqlalchemy import Column, String, Boolean, DateTime, ForeignKey, func
from sqlalchemy.dialects.postgresql import UUID

from app.database import Base


class Session(Base):
    __tablename__ = "sessions"

    id         = Column(UUID(as_uuid=True), primary_key=True, default=uuid4)

    # CASCADE means deleting a User row also deletes all their sessions
    user_id    = Column(
        UUID(as_uuid=True),
        ForeignKey("users.id", ondelete="CASCADE"),
        nullable=False,
        index=True,
    )

    # Only the SHA-256 hash of the refresh token is stored here — never the raw token.
    # If the database leaks, hashes cannot be turned back into working tokens.
    token_hash = Column(String, unique=True, nullable=False)

    expires_at = Column(DateTime(timezone=True), nullable=False)

    # True means this session is dead and the refresh token must be rejected.
    # Set to True on logout, rotation (after issuing a new token), or reuse detection.
    revoked    = Column(Boolean, default=False, nullable=False)

    created_at = Column(DateTime(timezone=True), server_default=func.now(), nullable=False)
