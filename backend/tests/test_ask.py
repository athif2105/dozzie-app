"""
Tests for POST /ask.

The ILMU HTTP call is always mocked — no real network calls are made.
"""
import base64
import json
from io import BytesIO
from unittest.mock import AsyncMock, MagicMock, patch

import pytest
from fastapi import HTTPException
from fastapi.testclient import TestClient
from PIL import Image

from app.main import app
from app.dependencies import get_current_user_id
import app.services.ask as ask_service

FAKE_USER_ID = "00000000-0000-0000-0000-000000000002"


def _jpeg_b64(width: int = 100, height: int = 100) -> str:
    buf = BytesIO()
    Image.new("RGB", (width, height), color=(128, 0, 0)).save(buf, format="JPEG")
    return base64.b64encode(buf.getvalue()).decode()


def _ilmu_response(text: str) -> MagicMock:
    mock = MagicMock()
    mock.json.return_value = {"choices": [{"message": {"content": text}}]}
    mock.raise_for_status = MagicMock()
    return mock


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


def _patch_ilmu(text: str):
    instance = AsyncMock()
    instance.__aenter__ = AsyncMock(return_value=instance)
    instance.__aexit__ = AsyncMock(return_value=None)
    instance.post = AsyncMock(return_value=_ilmu_response(text))
    return patch("app.services.ask.httpx.AsyncClient", return_value=instance)


# ── 1. Auth required ──────────────────────────────────────────────────────────

def test_auth_required():
    app.dependency_overrides.clear()
    c = TestClient(app)
    resp = c.post("/ask", json={"question": "hello"})
    assert resp.status_code in (401, 403)  # HTTPBearer raises 403; some FastAPI versions map to 401


# ── 2. Bad image rejected ─────────────────────────────────────────────────────

def test_bad_base64_rejected(client):
    resp = client.post("/ask", json={"image_base64": "!!!not-base64!!!"})
    assert resp.status_code == 400


def test_oversized_image_rejected(client):
    # Create a base64 string that decodes to more than 3 MB
    big = base64.b64encode(b"x" * (3 * 1024 * 1024 + 1)).decode()
    resp = client.post("/ask", json={"image_base64": big})
    assert resp.status_code == 400


def test_non_image_bytes_rejected(client):
    not_an_image = base64.b64encode(b"this is not an image").decode()
    resp = client.post("/ask", json={"image_base64": not_an_image})
    assert resp.status_code == 400


# ── 3. Rate limit ─────────────────────────────────────────────────────────────

def test_rate_limit_returns_429(client):
    with patch.object(
        ask_service._rate_limiter,
        "check",
        side_effect=HTTPException(status_code=429, detail="Rate limit exceeded"),
    ):
        resp = client.post("/ask", json={"question": "hello"})
    assert resp.status_code == 429


# ── 4. JSON fallback ──────────────────────────────────────────────────────────

def test_json_fallback_on_non_json_reply(client):
    # Plain text with no braces → returned as-is for chat-only requests
    raw = "Here is the translation in plain text."
    with _patch_ilmu(raw):
        resp = client.post("/ask", json={"question": "what is this?"})
    assert resp.status_code == 200
    assert resp.json()["reply"] == raw


def test_valid_json_reply_is_parsed(client):
    payload = {"original": "안녕", "headline": "Greeting", "english": "hello", "meaning": "greeting", "language": "Korean", "reply": "Hi!"}
    with _patch_ilmu(json.dumps(payload)):
        resp = client.post("/ask", json={"question": "translate"})
    assert resp.status_code == 200
    body = resp.json()
    assert body["original"] == "안녕"
    assert body["headline"] == "Greeting"
    assert body["language"] == "Korean"


def test_missing_headline_defaults_to_empty_string(client):
    # Model reply without headline — must not break the app
    payload = {"original": "안녕", "english": "hello", "meaning": "greeting", "language": "Korean", "reply": "Hi!"}
    with _patch_ilmu(json.dumps(payload)):
        resp = client.post("/ask", json={"question": "translate"})
    assert resp.status_code == 200
    body = resp.json()
    # headline absent or empty string — either is fine for backward compat
    assert body.get("headline", "") == ""


def test_english_field_never_contains_reading_it_as_written(client):
    # Backend must never inject commentary into "english"; prompt rule is verified
    # by asserting a clean model reply passes through without that phrase added.
    payload = {"original": "안녕", "english": "hello", "meaning": "greeting", "language": "Korean", "reply": "Hi!"}
    with _patch_ilmu(json.dumps(payload)):
        resp = client.post("/ask", json={"question": "translate"})
    body = resp.json()
    assert resp.status_code == 200
    assert "Reading it as written" not in body.get("english", "")


# ── 4b. Robust JSON parsing ───────────────────────────────────────────────────

def test_fenced_json_parses(client):
    payload = {"original": "வணக்கம்", "headline": "Welcome", "english": "hello", "meaning": "greeting", "language": "Tamil", "reply": "Hi!"}
    fenced = f"```json\n{json.dumps(payload)}\n```"
    with _patch_ilmu(fenced):
        resp = client.post("/ask", json={"question": "translate"})
    assert resp.status_code == 200
    body = resp.json()
    assert body["original"] == "வணக்கம்"
    assert body["headline"] == "Welcome"


def test_truncated_json_salvages_fields(client):
    # Simulate a truncated JSON — "reply" key never closed; headline and language present
    truncated = '{"original": "நன்றி", "headline": "Gratitude", "english": "thank you", "meaning": "gratitude", "language": "Tamil", "reply": "Sure'
    with _patch_ilmu(truncated):
        resp = client.post("/ask", json={"question": "translate"})
    body = resp.json()
    assert resp.status_code == 200
    assert body.get("original") == "நன்றி"
    assert body.get("headline") == "Gratitude"
    assert body.get("english") == "thank you"
    assert body.get("language") == "Tamil"
    assert "reply" not in body or "{" not in body.get("reply", "")


def test_total_garbage_returns_friendly_reply_no_braces(client):
    garbage = "xLKJHxxx}{{{broken"
    with _patch_ilmu(garbage):
        resp = client.post("/ask", json={"image_base64": _jpeg_b64()})
    body = resp.json()
    assert resp.status_code == 200
    reply = body.get("reply", "")
    assert "{" not in reply and "}" not in reply
    assert len(reply) > 0


# ── 5. Follow-up path uses chat model ─────────────────────────────────────────

def test_followup_uses_chat_model(client):
    captured: dict = {}

    async def fake_post(url, **kwargs):
        captured.update(kwargs.get("json", {}))
        return _ilmu_response('{"reply": "Sure!"}')

    instance = AsyncMock()
    instance.__aenter__ = AsyncMock(return_value=instance)
    instance.__aexit__ = AsyncMock(return_value=None)
    instance.post = AsyncMock(side_effect=fake_post)

    history = [
        {"role": "user", "content": "What does this mean?"},
        {"role": "assistant", "content": "It means hello."},
    ]

    with patch("app.services.ask.httpx.AsyncClient", return_value=instance):
        resp = client.post(
            "/ask", json={"question": "Tell me more", "history": history}
        )

    assert resp.status_code == 200
    assert captured.get("model") == ask_service.settings.ILMU_CHAT_MODEL
    assert captured.get("reasoning_effort") == ask_service.settings.ILMU_REASONING_EFFORT


def test_reasoning_effort_sent_on_image_request(client):
    captured: dict = {}

    async def fake_post(url, **kwargs):
        captured.update(kwargs.get("json", {}))
        return _ilmu_response('{"original": "x", "english": "x", "meaning": "x", "language": "Tamil", "reply": "hi"}')

    instance = AsyncMock()
    instance.__aenter__ = AsyncMock(return_value=instance)
    instance.__aexit__ = AsyncMock(return_value=None)
    instance.post = AsyncMock(side_effect=fake_post)

    with patch("app.services.ask.httpx.AsyncClient", return_value=instance):
        resp = client.post("/ask", json={"image_base64": _jpeg_b64()})

    assert resp.status_code == 200
    assert captured.get("reasoning_effort") == ask_service.settings.ILMU_REASONING_EFFORT
    assert captured.get("max_tokens") == 2000


def test_missing_usage_does_not_crash(client):
    # Response with no "usage" key — logging must handle it gracefully
    mock = MagicMock()
    mock.json.return_value = {"choices": [{"message": {"content": '{"reply": "ok"}'}}]}
    mock.raise_for_status = MagicMock()

    instance = AsyncMock()
    instance.__aenter__ = AsyncMock(return_value=instance)
    instance.__aexit__ = AsyncMock(return_value=None)
    instance.post = AsyncMock(return_value=mock)

    with patch("app.services.ask.httpx.AsyncClient", return_value=instance):
        resp = client.post("/ask", json={"question": "hello"})

    assert resp.status_code == 200


# ── 6. Part A: prompt accuracy rules ─────────────────────────────────────────

def test_system_prompt_forbids_inventing_details():
    prompt = ask_service._system_prompt()
    assert "Only state names" in prompt or "only state" in prompt.lower() or "visibly printed" in prompt


def test_system_prompt_reply_must_not_repeat_headline():
    prompt = ask_service._system_prompt()
    assert "Must NOT repeat" in prompt or "must not repeat" in prompt.lower()
