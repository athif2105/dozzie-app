"""Alembic environment — runs every time a migration command is executed.

It reads DATABASE_URL from the .env file via app.config so the connection
string is never hardcoded in alembic.ini or committed to Git.

It also imports Base.metadata so Alembic can compare the current database
schema against the SQLAlchemy models and generate migrations automatically
(autogenerate).
"""

import logging
from logging.config import fileConfig

from sqlalchemy import engine_from_config, pool
from alembic import context

from app.config import settings
from app.database import Base
import app.models  # noqa: F401 — registers User and Session with Base.metadata

# --- Alembic config object (represents alembic.ini) ---
config = context.config

# Wire up Python logging from alembic.ini
if config.config_file_name is not None:
    fileConfig(config.config_file_name)

logger = logging.getLogger("alembic.env")

# Inject the DATABASE_URL from the environment so alembic.ini stays clean
config.set_main_option("sqlalchemy.url", settings.DATABASE_URL)

# Alembic compares this metadata against the live database to autogenerate migrations
target_metadata = Base.metadata


def run_migrations_offline() -> None:
    """Generate SQL scripts without connecting to the database.
    Useful for reviewing migrations before applying them."""
    url = config.get_main_option("sqlalchemy.url")
    context.configure(
        url=url,
        target_metadata=target_metadata,
        literal_binds=True,
        dialect_opts={"paramstyle": "named"},
    )
    with context.begin_transaction():
        context.run_migrations()


def run_migrations_online() -> None:
    """Apply migrations directly to the connected database."""
    connectable = engine_from_config(
        config.get_section(config.config_ini_section, {}),
        prefix="sqlalchemy.",
        poolclass=pool.NullPool,
    )
    with connectable.connect() as connection:
        context.configure(connection=connection, target_metadata=target_metadata)
        with context.begin_transaction():
            context.run_migrations()


if context.is_offline_mode():
    run_migrations_offline()
else:
    run_migrations_online()
