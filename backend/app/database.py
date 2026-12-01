from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker, DeclarativeBase

from app.config import settings


class Base(DeclarativeBase):
    """All SQLAlchemy models inherit from this base.
    Alembic reads Base.metadata to generate migrations automatically."""
    pass


# Engine and session factory are created on first call to get_db(), not at import time.
# This prevents the database driver from being loaded when running tests that mock the DB.
_engine = None
_SessionLocal = None


def _get_session_factory():
    global _engine, _SessionLocal
    if _engine is None:
        _engine = create_engine(settings.DATABASE_URL)
        _SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=_engine)
    return _SessionLocal


def get_db():
    """FastAPI dependency that provides a database session per request
    and closes it cleanly when the request finishes."""
    db = _get_session_factory()()
    try:
        yield db
    finally:
        db.close()
