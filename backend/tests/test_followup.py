"""
Tests for POST /ask/followup.
All ILMU HTTP calls are mocked.
"""
import time
from unittest.mock import AsyncMock, MagicMock, patch

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.dependencies import get_current_user_id
import app.services.ask as ask_service

FAKE_USER_ID = "00000000-0000-0000-0000-000000000003"

_CONTEXT = {
    "original": "வணக்கம்",
    "english": "hello",
    "meaning": "A polite greeting in Tamil.",
    "language": "Tamil",
}


def _ilmu_response(text: str) -> MagicMock:
    mock = MagicMock()
    mock.json.return_value = {"choices": [{"message": {"content": text}}]}
    mock.raise_for_status = MagicMock()
    return mock


def _patch_ilmu(text: str = "It means a polite greeting."):
    instance = AsyncMock()
    instance.__aenter__ = AsyncMock(return_value=instance)
    instance.__aexit__ = AsyncMock(return_value=None)
    instance.post = AsyncMock(return_value=_ilmu_response(text))
    return patch("app.services.ask.httpx.AsyncClient", return_value=instance)


@pytest.fixture(autouse=True)
def auth_override():
    app.dependency_overrides[get_current_user_id] = lambda: FAKE_USER_ID
    yield
    app.dependency_overrides.clear()


@pytest.fixture(autouse=True)
def clean_state():
    ask_service._rate_limiter._stamps.clear()
    ask_service._rate_limiter._last_call.clear()
    ask_service._cache._store.clear()
    yield


@pytest.fixture
def client():
    return TestClient(app)


# ── 1. Happy path ─────────────────────────────────────────────────────────────

def test_followup_happy_path(client):
    with _patch_ilmu("It means a polite greeting in Tamil."):
        resp = client.post(
            "/ask/followup",
            json={"question": "What does this mean?", "context": _CONTEXT},
        )
    assert resp.status_code == 200
    body = resp.json()
    assert "reply" in body
    assert len(body["reply"]) > 0


# ── 2. Input validation ───────────────────────────────────────────────────────

def test_empty_question_rejected(client):
    resp = client.post(
        "/ask/followup",
        json={"question": "", "context": _CONTEXT},
    )
    assert resp.status_code == 422


def test_too_long_question_rejected(client):
    resp = client.post(
        "/ask/followup",
        json={"question": "x" * 1001, "context": _CONTEXT},
    )
    assert resp.status_code == 422


def test_bad_role_rejected(client):
    resp = client.post(
        "/ask/followup",
        json={
            "question": "What?",
            "context": _CONTEXT,
            "history": [{"role": "admin", "text": "hello"}],
        },
    )
    assert resp.status_code == 422


# ── 3. History trimmed to 8 ───────────────────────────────────────────────────

def test_history_trimmed_to_last_8(client):
    captured: dict = {}

    async def fake_post(url, **kwargs):
        captured.update(kwargs.get("json", {}))
        return _ilmu_response("ok")

    instance = AsyncMock()
    instance.__aenter__ = AsyncMock(return_value=instance)
    instance.__aexit__ = AsyncMock(return_value=None)
    instance.post = AsyncMock(side_effect=fake_post)

    history = [{"role": "user", "text": f"msg {i}"} for i in range(12)]

    with patch("app.services.ask.httpx.AsyncClient", return_value=instance):
        resp = client.post(
            "/ask/followup",
            json={"question": "latest?", "context": _CONTEXT, "history": history},
        )

    assert resp.status_code == 200
    # system prompt is 1 message; last 8 history items + 1 user question = 10 total
    messages = captured.get("messages", [])
    history_messages = [m for m in messages if m["role"] != "system"]
    assert len(history_messages) <= 9  # 8 history + 1 current question


# ── 4. Daily limit shared with /ask ──────────────────────────────────────────

def test_daily_limit_counted(client):
    # Exhaust the daily limit by stuffing stamps directly
    now = time.time()
    ask_service._rate_limiter._stamps[FAKE_USER_ID] = [
        now - i * 60 for i in range(ask_service._RATE_PER_DAY)
    ]
    with _patch_ilmu():
        resp = client.post(
            "/ask/followup",
            json={"question": "Any more?", "context": _CONTEXT},
        )
    assert resp.status_code == 429


# ── 5. Cooldown enforced ──────────────────────────────────────────────────────

def test_cooldown_enforced(client):
    # Simulate a request made 1 second ago (within the 3s cooldown)
    ask_service._rate_limiter._last_call[FAKE_USER_ID] = time.time() - 1.0
    with _patch_ilmu():
        resp = client.post(
            "/ask/followup",
            json={"question": "Too fast?", "context": _CONTEXT},
        )
    assert resp.status_code == 429
