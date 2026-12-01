# Import every model here so Base.metadata sees them all.
# Alembic reads Base.metadata to autogenerate migrations,
# so a model that is never imported here will be invisible to it.
from app.models.user import User        # noqa: F401
from app.models.session import Session  # noqa: F401
