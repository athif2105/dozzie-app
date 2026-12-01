"""
Authentication business logic.

Responsibilities:
  - Verify Google ID tokens
  - Find or create Dozzie users
  - Issue, rotate and revoke sessions (access + refresh tokens)
  - Delete user accounts

Nothing in this file sends HTTP responses — that is the router's job.
"""

import hashlib
import secrets
from datetime import datetime, timedelta, timezone

import jwt
from google.oauth2 import id_token
from google.auth.transport import requests as google_requests
from sqlalchemy.orm import Session as DbSession

from app.config import settings
from app.models.user import User
from app.models.session import Session


# ── Helpers ───────────────────────────────────────────────────────────────────

def _ensure_aware(dt: datetime) -> datetime:
    """Make a datetime timezone-aware (UTC) if it isn't already."""
    return dt if dt.tzinfo else dt.replace(tzinfo=timezone.utc)


# ── Google token verification ─────────────────────────────────────────────────

def verify_google_token(token: str, nonce: str) -> dict:
    """Verify the Google ID token and return its claims.

    Checks: signature, issuer, audience (client ID), expiry, and nonce.
    Raises ValueError if anything is wrong.
    """
    request = google_requests.Request()
    claims = id_token.verify_oauth2_token(token, request, settings.GOOGLE_CLIENT_ID)

    if claims.get("nonce") != nonce:
        raise ValueError("Nonce mismatch — possible replay attack")

    return claims


# ── User ──────────────────────────────────────────────────────────────────────

def get_or_create_user(db: DbSession, claims: dict) -> User:
    """Find the Dozzie user by Google sub, or create a new account.

    Keyed on `sub` (not email) because sub never changes even if the
    user updates their Google email address.
    """
    user = db.query(User).filter(User.google_sub == claims["sub"]).first()

    if user is None:
        user = User(
            google_sub   = claims["sub"],
            display_name = claims.get("name", ""),
            email        = claims["email"],
            photo_url    = claims.get("picture"),
        )
        db.add(user)
        db.flush()  # assigns user.id without committing yet

    return user


# ── Token creation ────────────────────────────────────────────────────────────

def _create_access_token(user_id: str) -> tuple[str, int]:
    """Return (jwt_string, expires_at_milliseconds)."""
    expires_at = datetime.now(timezone.utc) + timedelta(
        minutes=settings.ACCESS_TOKEN_EXPIRE_MINUTES
    )
    payload = {
        "sub": user_id,
        "exp": expires_at,
        "iat": datetime.now(timezone.utc),
    }
    token = jwt.encode(payload, settings.JWT_SECRET, algorithm=settings.JWT_ALGORITHM)
    return token, int(expires_at.timestamp() * 1000)


def create_session(db: DbSession, user_id: str) -> tuple[str, str, int]:
    """Create a new session and return (raw_refresh_token, access_token, expires_at_ms).

    Only the hash of the refresh token is stored — the raw value goes to the client.
    """
    raw_refresh = secrets.token_urlsafe(32)
    token_hash  = hashlib.sha256(raw_refresh.encode()).hexdigest()
    expires_at  = datetime.now(timezone.utc) + timedelta(days=settings.REFRESH_TOKEN_EXPIRE_DAYS)

    db.add(Session(
        user_id    = user_id,
        token_hash = token_hash,
        expires_at = expires_at,
    ))

    access_token, expires_at_ms = _create_access_token(user_id)
    return raw_refresh, access_token, expires_at_ms


# ── Session rotation ──────────────────────────────────────────────────────────

def rotate_session(db: DbSession, raw_refresh_token: str) -> tuple[str, str, int]:
    """Validate a refresh token, revoke it, and issue a fresh one.

    Reuse detection: if the token was already revoked, every session for
    that user is revoked immediately (the token may have been stolen).
    """
    token_hash = hashlib.sha256(raw_refresh_token.encode()).hexdigest()

    # Look up the session regardless of revoked state so we can detect reuse
    session = db.query(Session).filter(Session.token_hash == token_hash).first()

    if session is None:
        raise ValueError("Refresh token not found")

    if session.revoked:
        # Reuse detected — revoke every session for this user to be safe
        db.query(Session).filter(Session.user_id == session.user_id).update({"revoked": True})
        db.flush()
        raise ValueError("Refresh token reuse detected — all sessions revoked")

    if _ensure_aware(session.expires_at) < datetime.now(timezone.utc):
        session.revoked = True
        db.flush()
        raise ValueError("Refresh token expired")

    # Revoke the old token and issue a new one (rotation)
    session.revoked = True
    db.flush()
    return create_session(db, str(session.user_id))


# ── Revocation & deletion ─────────────────────────────────────────────────────

def revoke_session(db: DbSession, raw_refresh_token: str) -> None:
    """Revoke a single session. Used by logout."""
    token_hash = hashlib.sha256(raw_refresh_token.encode()).hexdigest()
    session = db.query(Session).filter(Session.token_hash == token_hash).first()
    if session:
        session.revoked = True


def revoke_all_sessions(db: DbSession, user_id: str) -> None:
    """Revoke every session for a user. Used before account deletion."""
    db.query(Session).filter(Session.user_id == user_id).update({"revoked": True})


def delete_user(db: DbSession, user_id: str) -> None:
    """Delete the user row. Sessions are removed automatically by CASCADE."""
    user = db.query(User).filter(User.id == user_id).first()
    if user:
        db.delete(user)
