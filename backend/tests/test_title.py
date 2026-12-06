"""
Tests for POST /ask/title.
All ILMU HTTP calls are mocked.
"""
import time
from unittest.mock import AsyncMock, MagicMock, patch

import pytest
from fastapi.testclient import TestClient

from app.main import app
from app.dependencies import get_current_user_id
import app.services.ask as ask_service

FAKE_USER_ID = "00000000-0000-0000-0000-000000000004"


def _ilmu_response(text: str) -> MagicMock:
    mock = MagicMock()
    mock.json.return_value = {"choices": [{"message": {"content": text}}]}
    mock.raise_for_status = MagicMock()
    return mock


def _patch_ilmu(text: str = "Tamil Greeting"):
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
    ask_service._title_rate_limiter._stamps.clear()
    yield


@pytest.fixture
def client():
    return TestClient(app)


# ── 1. clean_title ───────────────────────────────────────────────────────────

def test_clean_title_strips_quotes():
    assert ask_service.clean_title('"Tamil Greeting"') == "Tamil Greeting"
    assert ask_service.clean_title("'Tamil Greeting'") == "Tamil Greeting"


def test_clean_title_strips_title_prefix():
    assert ask_service.clean_title("Title: Tamil Greeting") == "Tamil Greeting"
    assert ask_service.clean_title("TITLE:Tamil Greeting") == "Tamil Greeting"


def test_clean_title_removes_em_en_dashes():
    assert ask_service.clean_title("Hello—World") == "HelloWorld"
    assert ask_service.clean_title("Hello–World") == "HelloWorld"


def test_clean_title_removes_emoji():
    result = ask_service.clean_title("\U0001f600 Tamil Greeting")
    assert "\U0001f600" not in result
    assert "Tamil Greeting" in result


def test_clean_title_truncates_to_40_on_word_boundary():
    long = "This is a very long title that definitely exceeds forty characters in total"
    result = ask_service.clean_title(long)
    assert len(result) <= 40
    assert not result.endswith(" ")


def test_clean_title_empty_string():
    assert ask_service.clean_title("") == ""
    assert ask_service.clean_title("   ") == ""


def test_clean_title_strips_trailing_punctuation():
    assert ask_service.clean_title("Tamil Greeting.") == "Tamil Greeting"
    assert ask_service.clean_title("Tamil Greeting!") == "Tamil Greeting"


# ── 2. Success ───────────────────────────────────────────────────────────────

def test_title_happy_path(client):
    with _patch_ilmu("Tamil Greeting"):
        resp = client.post(
            "/ask/title",
            json={"user_message": "What does this mean?"},
        )
    assert resp.status_code == 200
    assert resp.json() == {"title": "Tamil Greeting"}


def test_title_with_assistant_reply(client):
    with _patch_ilmu("Tamil Politeness"):
        resp = client.post(
            "/ask/title",
            json={
                "user_message": "What does this mean?",
                "assistant_reply": "It means hello, a polite greeting.",
            },
        )
    assert resp.status_code == 200
    assert "title" in resp.json()


# ── 3. Retry behaviour ───────────────────────────────────────────────────────

def _make_client_mock(side_effects: list):
    async def _post(url, **kwargs):
        effect = side_effects.pop(0)
        if isinstance(effect, BaseException):
            raise effect
        return effect

    instance = AsyncMock()
    instance.__aenter__ = AsyncMock(return_value=instance)
    instance.__aexit__ = AsyncMock(return_value=None)
    instance.post = AsyncMock(side_effect=_post)
    return instance


def test_timeout_then_success(client):
    import httpx

    effects = [httpx.TimeoutException("timeout"), _ilmu_response("Retry Title")]
    mock_client = _make_client_mock(effects)

    with patch("app.services.ask.httpx.AsyncClient", return_value=mock_client):
        resp = client.post("/ask/title", json={"user_message": "Retry?"})

    assert resp.status_code == 200
    assert resp.json()["title"] == "Retry Title"


def test_two_timeouts_return_504(client):
    import httpx

    effects = [httpx.TimeoutException("t"), httpx.TimeoutException("t")]
    mock_client = _make_client_mock(effects)

    with patch("app.services.ask.httpx.AsyncClient", return_value=mock_client):
        resp = client.post("/ask/title", json={"user_message": "Fail?"})

    assert resp.status_code == 504


def test_two_5xx_return_502(client):
    import httpx

    def _make_5xx():
        err_resp = MagicMock()
        err_resp.status_code = 500
        err_resp.text = "internal error"
        return httpx.HTTPStatusError("500", request=MagicMock(), response=err_resp)

    effects = [_make_5xx(), _make_5xx()]
    mock_client = _make_client_mock(effects)

    with patch("app.services.ask.httpx.AsyncClient", return_value=mock_client):
        resp = client.post("/ask/title", json={"user_message": "Fail?"})

    assert resp.status_code == 502


def test_empty_reply_triggers_retry(client):
    effects = [_ilmu_response(""), _ilmu_response("Second Try")]
    mock_client = _make_client_mock(effects)

    with patch("app.services.ask.httpx.AsyncClient", return_value=mock_client):
        resp = client.post("/ask/title", json={"user_message": "Empty?"})

    assert resp.status_code == 200
    assert resp.json()["title"] == "Second Try"


# ── 4. Limiter isolation ─────────────────────────────────────────────────────

def test_title_does_not_increment_followup_limiter(client):
    before = list(ask_service._rate_limiter._stamps.get(FAKE_USER_ID, []))
    with _patch_ilmu("Some Title"):
        client.post("/ask/title", json={"user_message": "What?"})
    after = ask_service._rate_limiter._stamps.get(FAKE_USER_ID, [])
    assert list(after) == before


def test_title_does_not_check_cooldown(client):
    # Place a very recent call in the followup limiter's cooldown window
    ask_service._rate_limiter._last_call[FAKE_USER_ID] = time.time()
    with _patch_ilmu("Title Despite Cooldown"):
        resp = client.post("/ask/title", json={"user_message": "Should work?"})
    assert resp.status_code == 200


def test_title_limiter_blocks_after_40(client):
    now = time.time()
    ask_service._title_rate_limiter._stamps[FAKE_USER_ID] = [
        now - i for i in range(ask_service._TITLE_PER_DAY)
    ]
    with _patch_ilmu():
        resp = client.post("/ask/title", json={"user_message": "Over limit?"})
    assert resp.status_code == 429
    assert resp.json()["detail"] == "Title limit reached"
    assert "Rate limit exceeded" not in resp.json()["detail"]


# ── 5. Auth required ─────────────────────────────────────────────────────────

def test_title_auth_required():
    app.dependency_overrides.clear()
    c = TestClient(app)
    resp = c.post("/ask/title", json={"user_message": "hello"})
    assert resp.status_code in (401, 403)


# ── 6. Input validation ──────────────────────────────────────────────────────

def test_empty_user_message_rejected(client):
    resp = client.post("/ask/title", json={"user_message": ""})
    assert resp.status_code == 422


def test_too_long_user_message_rejected(client):
    resp = client.post("/ask/title", json={"user_message": "x" * 1001})
    assert resp.status_code == 422


def test_too_long_assistant_reply_rejected(client):
    resp = client.post(
        "/ask/title",
        json={"user_message": "hi", "assistant_reply": "x" * 1001},
    )
    assert resp.status_code == 422
