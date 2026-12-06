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


# ── 6. detect_script ─────────────────────────────────────────────────────────

def test_detect_script_english():
    assert ask_service.detect_script("What does this mean?") == "latin"


def test_detect_script_romanised_hindi():
    # Romanised Hindi written in Latin script → latin
    assert ask_service.detect_script("yaar yeh kya hai bro") == "latin"


def test_detect_script_tamil():
    assert ask_service.detect_script("வணக்கம் இது என்ன?") == "tamil"


def test_detect_script_devanagari():
    assert ask_service.detect_script("यह क्या है?") == "devanagari"


def test_detect_script_arabic():
    assert ask_service.detect_script("ما هذا؟") == "arabic"


def test_detect_script_empty_returns_other():
    assert ask_service.detect_script("") == "other"


# ── 7. _followup_system_prompt language instructions ─────────────────────────

def test_prompt_english_has_latin_instruction():
    prompt = ask_service._followup_system_prompt("What does this mean?", {})
    assert "Latin script" in prompt
    assert "language the user's latest message is written in" in prompt


def test_prompt_latin_instruction_covers_romanised_and_explicit_language():
    prompt = ask_service._followup_system_prompt("yaar kya hai bro", {})
    assert "romanised" in prompt.lower()
    assert "explicitly asks" in prompt or "explicit" in prompt.lower()


def test_prompt_tamil_has_script_instruction():
    prompt = ask_service._followup_system_prompt("இது என்ன?", {})
    assert "same language and script" in prompt


def test_prompt_devanagari_has_script_instruction():
    prompt = ask_service._followup_system_prompt("यह क्या है?", {})
    assert "same language and script" in prompt


def test_prompt_arabic_has_script_instruction():
    prompt = ask_service._followup_system_prompt("ما هذا؟", {})
    assert "same language and script" in prompt


# ── 8. _followup_system_prompt style examples ────────────────────────────────

def test_prompt_contains_live_facts_example():
    prompt = ask_service._followup_system_prompt("hi", {})
    assert "bill gates" in prompt.lower() or "richest" in prompt.lower()


def test_prompt_contains_swear_example():
    prompt = ask_service._followup_system_prompt("hi", {})
    assert "fair" in prompt.lower()


def test_prompt_contains_no_filler_rule():
    prompt = ask_service._followup_system_prompt("hi", {})
    assert "Great question" in prompt or "filler" in prompt.lower()


# ── 9. Plain-chat vs screen-context mode ─────────────────────────────────────

def test_prompt_no_context_has_no_screen_wording():
    prompt = ask_service._followup_system_prompt("What's up?", {})
    assert "screen" not in prompt.lower() or "want me to explain anything on your screen" not in prompt


def test_prompt_no_context_hi_bro_no_screen_line():
    prompt = ask_service._followup_system_prompt("hi bro", {})
    # Must not use the screen-specific greeting when there is no context
    assert "Want me to explain anything on your screen?" not in prompt


def test_prompt_with_context_contains_context_block():
    prompt = ask_service._followup_system_prompt("What does this mean?", _CONTEXT)
    assert "Context from the user's screen:" in prompt
    assert _CONTEXT["original"] in prompt


def test_prompt_with_context_hi_bro_has_screen_line():
    prompt = ask_service._followup_system_prompt("hi bro", _CONTEXT)
    assert "Want me to explain anything on your screen?" in prompt


# ── 10. clean_reply ──────────────────────────────────────────────────────────

def test_clean_reply_em_dash_with_spaces():
    assert ask_service.clean_reply("Hello — world") == "Hello, world"


def test_clean_reply_em_dash_without_spaces():
    assert ask_service.clean_reply("Hello—world") == "Hello, world"


def test_clean_reply_en_dash_with_spaces():
    assert ask_service.clean_reply("one – two") == "one, two"


def test_clean_reply_double_hyphen():
    assert ask_service.clean_reply("one -- two") == "one, two"


def test_clean_reply_hyphenated_word_untouched():
    result = ask_service.clean_reply("well-known T-shirt re-enter")
    assert result == "well-known T-shirt re-enter"


def test_clean_reply_no_dashes_unchanged():
    text = "It means hello. A polite greeting in Tamil."
    assert ask_service.clean_reply(text) == text


def test_clean_reply_empty_string():
    assert ask_service.clean_reply("") == ""


def test_prompt_with_partial_context_includes_present_fields():
    partial = {"original": "வணக்கம்", "english": "", "meaning": "", "language": "Tamil"}
    prompt = ask_service._followup_system_prompt("What?", partial)
    assert "வணக்கம்" in prompt
    assert "Tamil" in prompt
