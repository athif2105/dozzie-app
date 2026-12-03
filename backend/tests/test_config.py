"""Tests for app/config.py — focused on the DATABASE_URL scheme normalisation."""
import pytest
from app.config import Settings

_BASE_KWARGS = dict(
    JWT_SECRET="s",
    GOOGLE_CLIENT_ID="g",
    ILMU_API_KEY="k",
    ILMU_BASE_URL="https://ilmu.test/v1",
)


def _url(scheme: str) -> str:
    return f"{scheme}://user:pass@host:5432/db"


@pytest.mark.parametrize("raw,expected_prefix", [
    ("postgres://user:pass@host:5432/db",    "postgresql+psycopg2://"),
    ("postgresql://user:pass@host:5432/db",  "postgresql+psycopg2://"),
    # Already has the right dialect — must not be double-patched
    ("postgresql+psycopg2://user:pass@host:5432/db", "postgresql+psycopg2://"),
])
def test_database_url_scheme_normalised(raw, expected_prefix):
    s = Settings(DATABASE_URL=raw, **_BASE_KWARGS)
    assert s.DATABASE_URL.startswith(expected_prefix)
    # Credentials and host must be preserved
    assert "user:pass@host:5432/db" in s.DATABASE_URL
