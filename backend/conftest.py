"""
Root-level conftest.py — runs before any test file is imported.

Sets dummy environment variables so pydantic-settings can build the
Settings object without a real .env file. These values are never used
for actual auth operations — every auth call in tests is mocked.
"""
import os

os.environ.setdefault("DATABASE_URL",    "postgresql+psycopg2://test:test@localhost:5432/test")
os.environ.setdefault("JWT_SECRET",      "test-only-secret-not-for-production")
os.environ.setdefault("GOOGLE_CLIENT_ID","test-client-id.apps.googleusercontent.com")
os.environ.setdefault("ILMU_API_KEY",    "test-ilmu-key")
os.environ.setdefault("ILMU_BASE_URL",   "https://ilmu.test")
