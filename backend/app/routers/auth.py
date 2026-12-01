import hashlib

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session as DbSession

from app.database import get_db
from app.models.session import Session
from app.schemas.auth import (
    AuthResponse,
    GoogleSignInRequest,
    RefreshRequest,
    RefreshResponse,
)
import app.services.auth as auth_service

router = APIRouter(prefix="/auth", tags=["auth"])


@router.post("/google", response_model=AuthResponse)
def sign_in_with_google(body: GoogleSignInRequest, db: DbSession = Depends(get_db)):
    """
    Verify a Google ID token and return Dozzie session tokens.

    Steps:
      1. Verify the Google ID token signature, audience, expiry and nonce.
      2. Find the Dozzie user by Google sub, or create a new account.
      3. Issue an access token (15 min JWT) and a refresh token (30 day opaque secret).
      4. Store a hash of the refresh token in the Sessions table.
      5. Return both tokens and the user's profile.
    """
    try:
        claims = auth_service.verify_google_token(body.id_token, body.nonce)
    except Exception:
        raise HTTPException(status_code=401, detail="Invalid Google token")

    user = auth_service.get_or_create_user(db, claims)
    raw_refresh, access_token, expires_at_ms = auth_service.create_session(db, str(user.id))
    db.commit()

    return AuthResponse(
        access_token = access_token,
        refresh_token = raw_refresh,
        expires_at   = expires_at_ms,
        user_id      = str(user.id),
        display_name = user.display_name,
        email        = user.email,
        photo_url    = user.photo_url,
    )


@router.post("/refresh", response_model=RefreshResponse)
def refresh(body: RefreshRequest, db: DbSession = Depends(get_db)):
    """
    Rotate the refresh token and issue a new access token.

    The old refresh token is revoked immediately — it cannot be used again.
    If a revoked token is presented (reuse), all sessions for that user are
    revoked as a security measure.
    """
    try:
        raw_refresh, access_token, expires_at_ms = auth_service.rotate_session(
            db, body.refresh_token
        )
        db.commit()
    except ValueError:
        raise HTTPException(status_code=401, detail="Invalid or expired refresh token")

    return RefreshResponse(
        access_token  = access_token,
        refresh_token = raw_refresh,
        expires_at    = expires_at_ms,
    )


@router.post("/logout", status_code=204)
def logout(body: RefreshRequest, db: DbSession = Depends(get_db)):
    """Revoke the refresh token. The access token expires naturally after 15 minutes."""
    auth_service.revoke_session(db, body.refresh_token)
    db.commit()


@router.delete("/account", status_code=204)
def delete_account(body: RefreshRequest, db: DbSession = Depends(get_db)):
    """
    Revoke all sessions and permanently delete the user and all their data.

    Requires the refresh token to identify the user.
    Phase 4 will replace this with JWT middleware authentication.
    """
    token_hash = hashlib.sha256(body.refresh_token.encode()).hexdigest()
    session = db.query(Session).filter(Session.token_hash == token_hash).first()

    if session is None:
        raise HTTPException(status_code=401, detail="Invalid token")

    user_id = str(session.user_id)
    auth_service.revoke_all_sessions(db, user_id)
    auth_service.delete_user(db, user_id)
    db.commit()
