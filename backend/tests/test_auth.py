"""
Tests for POST /auth/google — nonce handling.

Google's id_token.verify_oauth2_token is mocked so these tests never make
real network calls. The database dependency is replaced with a MagicMock.
"""
from unittest.mock import MagicMock, patch
from uuid import UUID

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.database import get_db

FAKE_NONCE   = "test-nonce-abc123"
FAKE_USER_ID = "00000000-0000-0000-0000-000000000001"

# Claims that Google would return for a valid token with the correct nonce
_VALID_CLAIMS = {
    "sub":   "google_sub_123",
    "email": "test@example.com",
    "name":  "Test User",
    "nonce": FAKE_NONCE,
}


@pytest.fixture(autouse=True)
def override_db():
    """Replace the real database session with a MagicMock for every test."""
    mock_db = MagicMock()
    app.dependency_overrides[get_db] = lambda: mock_db
    yield mock_db
    app.dependency_overrides.clear()


@pytest.fixture
def client():
    return TestClient(app)


@pytest.fixture
def fake_user():
    user             = MagicMock()
    user.id          = UUID(FAKE_USER_ID)
    user.display_name = "Test User"
    user.email       = "test@example.com"
    user.photo_url   = None
    return user


# ── Tests ─────────────────────────────────────────────────────────────────────

def test_correct_nonce_is_accepted(client, fake_user):
    """A sign-in where request nonce matches the token's nonce claim returns 200."""
    with (
        patch("app.services.auth.id_token.verify_oauth2_token", return_value=_VALID_CLAIMS),
        patch("app.services.auth.get_or_create_user", return_value=fake_user),
        patch("app.services.auth.create_session", return_value=("raw_refresh", "access.jwt", 9_999_999_000)),
    ):
        response = client.post(
            "/auth/google",
            json={"id_token": "fake.google.token", "nonce": FAKE_NONCE},
        )

    assert response.status_code == 200
    body = response.json()
    assert body["access_token"] == "access.jwt"
    assert body["refresh_token"] == "raw_refresh"
    assert body["user_id"] == FAKE_USER_ID


def test_wrong_nonce_is_rejected(client):
    """A sign-in where the token's nonce does not match the request nonce returns 401."""
    claims_wrong_nonce = {**_VALID_CLAIMS, "nonce": "completely-different-nonce"}

    with patch("app.services.auth.id_token.verify_oauth2_token", return_value=claims_wrong_nonce):
        response = client.post(
            "/auth/google",
            json={"id_token": "fake.google.token", "nonce": FAKE_NONCE},
        )

    assert response.status_code == 401
    assert response.json()["detail"] == "Invalid Google token"


def test_missing_nonce_in_request_is_rejected(client):
    """A request body that omits the nonce field entirely is rejected with 422."""
    response = client.post("/auth/google", json={"id_token": "fake.google.token"})

    assert response.status_code == 422


def test_token_without_nonce_claim_is_rejected(client):
    """A Google token that carries no nonce claim is rejected with 401.

    This covers the case where claims.get('nonce') returns None:
    None != FAKE_NONCE → ValueError → 401.
    """
    claims_no_nonce = {k: v for k, v in _VALID_CLAIMS.items() if k != "nonce"}

    with patch("app.services.auth.id_token.verify_oauth2_token", return_value=claims_no_nonce):
        response = client.post(
            "/auth/google",
            json={"id_token": "fake.google.token", "nonce": FAKE_NONCE},
        )

    assert response.status_code == 401
    assert response.json()["detail"] == "Invalid Google token"
