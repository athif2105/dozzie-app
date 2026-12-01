from uuid import uuid4

from sqlalchemy import Column, String, DateTime, func
from sqlalchemy.dialects.postgresql import UUID

from app.database import Base


class User(Base):
    __tablename__ = "users"

    # UUID primary key — not guessable, safe to include in tokens and URLs
    id          = Column(UUID(as_uuid=True), primary_key=True, default=uuid4)

    # Stable Google identifier — never changes, used as the lookup key
    google_sub  = Column(String, unique=True, nullable=False, index=True)

    display_name = Column(String, nullable=False, default="")
    email        = Column(String, nullable=False)
    photo_url    = Column(String, nullable=True)
    created_at   = Column(DateTime(timezone=True), server_default=func.now(), nullable=False)
