import base64
import hashlib
import json
import logging
import pathlib
import time
from collections import defaultdict
from datetime import datetime
from io import BytesIO
from zoneinfo import ZoneInfo

import httpx
from fastapi import HTTPException
from PIL import Image, UnidentifiedImageError

from app.config import settings

_DEBUG_DIR = pathlib.Path(__file__).parent.parent.parent / "debug"

logger = logging.getLogger(__name__)

_MAX_IMAGE_BYTES = 3 * 1024 * 1024
_MAX_LONG_EDGE = 1280
_RATE_PER_MINUTE = 20
_RATE_PER_DAY = 200
_CACHE_TTL = 600


_COOLDOWN_SECS = 3.0


class _RateLimiter:
    def __init__(self):
        self._stamps: dict[str, list[float]] = defaultdict(list)
        self._last_call: dict[str, float] = {}

    def check(self, user_id: str) -> None:
        now = time.time()
        last = self._last_call.get(user_id, 0.0)
        if now - last < _COOLDOWN_SECS:
            raise HTTPException(status_code=429, detail="Please wait a moment before asking again")
        stamps = self._stamps[user_id]
        stamps[:] = [t for t in stamps if now - t < 86400]
        per_minute = sum(1 for t in stamps if now - t < 60)
        if per_minute >= _RATE_PER_MINUTE or len(stamps) >= _RATE_PER_DAY:
            raise HTTPException(status_code=429, detail="Rate limit exceeded")
        self._last_call[user_id] = now
        stamps.append(now)


class _Cache:
    def __init__(self):
        self._store: dict[tuple, tuple] = {}

    def get(self, key: tuple) -> dict | None:
        entry = self._store.get(key)
        if entry and time.time() < entry[1]:
            return entry[0]
        return None

    def set(self, key: tuple, value: dict) -> None:
        self._store[key] = (value, time.time() + _CACHE_TTL)


_rate_limiter = _RateLimiter()
_cache = _Cache()


def _process_image(image_base64: str) -> str:
    try:
        raw = base64.b64decode(image_base64, validate=True)
    except Exception:
        raise HTTPException(status_code=400, detail="Invalid base64 encoding")

    if len(raw) > _MAX_IMAGE_BYTES:
        raise HTTPException(status_code=400, detail="Image exceeds 3 MB")

    try:
        img = Image.open(BytesIO(raw))
        img.verify()
        img = Image.open(BytesIO(raw))  # re-open after verify() exhausts the stream
    except UnidentifiedImageError:
        raise HTTPException(status_code=400, detail="Cannot decode image")
    except Exception:
        raise HTTPException(status_code=400, detail="Cannot decode image")

    if img.format not in ("JPEG", "PNG"):
        raise HTTPException(status_code=400, detail="Image must be JPEG or PNG")

    w, h = img.size
    long_edge = max(w, h)
    # Downscale only — never upscale; floor at 1024px so text images aren't shrunk too far
    if long_edge > _MAX_LONG_EDGE:
        scale = _MAX_LONG_EDGE / long_edge
        new_w, new_h = max(1, int(w * scale)), max(1, int(h * scale))
        img = img.resize((new_w, new_h), Image.LANCZOS)

    buf = BytesIO()
    img.convert("RGB").save(buf, format="JPEG", quality=90)
    jpeg_bytes = buf.getvalue()

    if settings.DEBUG_SAVE_IMAGES:
        _DEBUG_DIR.mkdir(exist_ok=True)
        dest = _DEBUG_DIR / "last_ask.jpg"
        dest.write_bytes(jpeg_bytes)
        fw, fh = img.size
        logger.info("debug image saved path=%s w=%d h=%d bytes=%d", dest, fw, fh, len(jpeg_bytes))

    return base64.b64encode(jpeg_bytes).decode()


_FRIENDLY_FALLBACK = "Dozzie read the text but ran out of space. Try circling a smaller part."
_KNOWN_FIELDS = ("original", "headline", "english", "meaning", "reply", "language")


def _parse_reply(raw: str, *, is_image: bool) -> dict:
    """Extract a JSON dict from the model's reply robustly.

    Strategy (in order):
    1. Strip markdown code fences and try full parse.
    2. Find the first '{' … last '}' and try that substring.
    3. Salvage individual fields from a truncated / broken JSON string.
    4. If nothing useful found and this is an image request, return friendly fallback.
       Otherwise return raw text in "reply" (safe for chat-only responses).
    """
    import re

    text = raw.strip()

    # 1. Strip ```json … ``` fences
    fenced = re.sub(r"^```[a-zA-Z]*\n?", "", text)
    fenced = re.sub(r"\n?```$", "", fenced).strip()
    def _clean_dict(d: dict) -> dict:
        if "reply" in d:
            d["reply"] = clean_reply(d["reply"])
        return d

    try:
        result = json.loads(fenced)
        if isinstance(result, dict):
            result.pop("reasoning", None)
            result.pop("reasoning_content", None)
            return _clean_dict(result)
    except json.JSONDecodeError:
        pass

    # 2. Extract first { … last } block
    start = fenced.find("{")
    end = fenced.rfind("}")
    if start != -1 and end > start:
        try:
            result = json.loads(fenced[start : end + 1])
            if isinstance(result, dict):
                result.pop("reasoning", None)
                result.pop("reasoning_content", None)
                return _clean_dict(result)
        except json.JSONDecodeError:
            pass

    # 3. Salvage individual fields from truncated JSON
    salvaged: dict = {}
    for field in _KNOWN_FIELDS:
        # match  "field": "value"  — value may be incomplete if truncated
        m = re.search(rf'"{field}"\s*:\s*"((?:[^"\\]|\\.)*)"', fenced)
        if m:
            salvaged[field] = m.group(1)
    if salvaged:
        salvaged.setdefault("headline", "")
        if "reply" in salvaged:
            salvaged["reply"] = clean_reply(salvaged["reply"])
        return salvaged

    # 4. Nothing useful — guard against raw JSON leaking into the card
    if is_image:
        logger.warning("ILMU reply unparseable (image): %r", raw[:500])
        return {"reply": _FRIENDLY_FALLBACK}

    # For chat/follow-up, plain text is fine as long as it has no JSON braces
    if "{" not in raw and "}" not in raw:
        return {"reply": clean_reply(raw)}

    logger.warning("ILMU reply unparseable (chat): %r", raw[:500])
    return {"reply": _FRIENDLY_FALLBACK}


_TITLE_PER_DAY = 40


class _TitleRateLimiter:
    def __init__(self):
        self._stamps: dict[str, list[float]] = defaultdict(list)

    def check(self, user_id: str) -> None:
        now = time.time()
        stamps = self._stamps[user_id]
        stamps[:] = [t for t in stamps if now - t < 86400]
        if len(stamps) >= _TITLE_PER_DAY:
            raise HTTPException(status_code=429, detail="Title limit reached")
        stamps.append(now)


_title_rate_limiter = _TitleRateLimiter()


def clean_reply(text: str) -> str:
    """Remove em/en dashes from conversational reply text.

    Rules:
    - " — ", " – ", " -- " → ", "
    - Remaining "—" or "–" → ", "
    - Clean up: ",," → ",", ".," → ".", double spaces → single
    - Hyphenated words (e.g. well-known) are untouched — only ASCII hyphens
      surrounded by word characters on both sides are left alone.
    """
    import re

    s = text
    # Spaced variants first (preserves word-boundary hyphens)
    s = s.replace(" — ", ", ").replace(" – ", ", ").replace(" -- ", ", ")
    # Bare em/en dashes
    s = s.replace("—", ", ").replace("–", ", ")
    # Tidy up artefacts
    s = re.sub(r",\s*,", ",", s)
    s = re.sub(r"\.\s*,", ".", s)
    s = re.sub(r"  +", " ", s)
    return s.strip()


def clean_title(text: str) -> str:
    """Post-process a model-generated chat title.

    - Strip surrounding whitespace/newlines.
    - Strip surrounding quotes (' or ") and a leading "Title:" prefix.
    - Remove emoji (characters in Unicode Emoji ranges).
    - Remove em/en dashes; remove trailing punctuation (.,;:!?).
    - Collapse multiple spaces.
    - Truncate to 40 chars on a word boundary (never mid-word).
    """
    import re
    import unicodedata

    s = text.strip()
    # Strip leading "Title:" (case-insensitive)
    s = re.sub(r"(?i)^title\s*:\s*", "", s).strip()
    # Strip surrounding quotes
    s = re.sub(r'^["\']|["\']$', "", s).strip()
    # Remove emoji: Emoticons, Misc Symbols, Symbols+Pictographs, etc.
    s = "".join(
        ch for ch in s
        if not (
            0x1F600 <= ord(ch) <= 0x1F64F
            or 0x1F300 <= ord(ch) <= 0x1F5FF
            or 0x1F680 <= ord(ch) <= 0x1F6FF
            or 0x1F900 <= ord(ch) <= 0x1F9FF
            or 0x2600 <= ord(ch) <= 0x26FF
            or 0x2700 <= ord(ch) <= 0x27BF
            or unicodedata.category(ch) == "So"
        )
    )
    # Remove em/en dashes
    s = s.replace("—", "").replace("–", "").replace("--", "")
    # Strip trailing punctuation
    s = re.sub(r'[.,;:!?]+$', "", s).strip()
    # Collapse spaces
    s = re.sub(r"  +", " ", s).strip()
    # Truncate to 40 chars on a word boundary
    if len(s) > 40:
        truncated = s[:40].rsplit(" ", 1)[0]
        s = truncated if truncated else s[:40]
    return s


def _system_prompt() -> str:
    today = datetime.now(ZoneInfo("Asia/Kuala_Lumpur")).strftime("%Y-%m-%d")
    return (
        f"You are Dozzie, a friendly pet companion. Reply in simple English. "
        f"Today's date is {today} (Asia/Kuala_Lumpur), so never call a current date 'future'. "
        "STRICT ACCURACY RULES — apply to every field:\n"
        "  - Only state names, numbers, places and facts that are visibly printed in the selected region.\n"
        "  - If a word, name or detail is not clearly visible, do NOT guess or invent it. "
        "Instead write (unclear) or (cut off) in that field.\n"
        "  - Ignore like counts, share counts, icons and other UI chrome outside the selected text.\n"
        "Rules for each JSON field:\n"
        "  original: verbatim transcription of only the visible text in the selected region.\n"
        "  headline: one short English line (max 12 words) for what was circled. "
        "If the circled content has its own headline or title, translate that. "
        "Otherwise write a short title that summarises it. "
        "Empty string if there is nothing sensible.\n"
        "  english: English translation of the BODY text only. "
        "Must NOT repeat or paraphrase the headline. "
        "No commentary, no transliteration, no notes about uncertainty, no language name.\n"
        "  meaning: at most 3 short sentences covering slang, tone and context. "
        "Put uncertainty notes here, not in english or reply.\n"
        "  language: name of the language (e.g. Tamil, Malay, Indonesian, Bengali, English). "
        "Rp/rupiah/UMR/Passpor → Indonesian; RM/pasport → Malay. "
        "If mixed or unsure, say so (e.g. Mixed Malay/English).\n"
        "  reply: a short friendly message for the user. Must NOT repeat the headline.\n"
        'Return JSON: {"original": "...", "headline": "...", "english": "...", "meaning": "...", "language": "...", "reply": "..."}'
    )


async def call_ilmu(
    user_id: str,
    question: str | None,
    image_base64: str | None,
    history: list[dict],
) -> dict:
    _rate_limiter.check(user_id)

    img_b64 = _process_image(image_base64) if image_base64 else None

    img_hash = (
        hashlib.sha256(image_base64.encode()).hexdigest() if image_base64 else None
    )
    cache_key = (user_id, img_hash, question)
    cached = _cache.get(cache_key)
    if cached is not None:
        return cached

    sys_prompt = _system_prompt()

    if img_b64:
        model = settings.ILMU_VISION_MODEL
        content: list[dict] = [
            {"type": "image_url", "image_url": {"url": f"data:image/jpeg;base64,{img_b64}"}}
        ]
        if question:
            content.append({"type": "text", "text": question})
        messages = [
            {"role": "system", "content": sys_prompt},
            {"role": "user", "content": content},
        ]
    else:
        model = settings.ILMU_CHAT_MODEL
        messages = [{"role": "system", "content": sys_prompt}]
        for item in history[-6:]:
            messages.append({"role": item["role"], "content": item["content"]})
        if question:
            messages.append({"role": "user", "content": question})

    # ILMU_BASE_URL already ends with /v1 — append only /chat/completions
    url = f"{settings.ILMU_BASE_URL.rstrip('/')}/chat/completions"
    effort = settings.ILMU_REASONING_EFFORT

    t0 = time.monotonic()
    try:
        async with httpx.AsyncClient(timeout=60.0) as client:
            resp = await client.post(
                url,
                headers={"Authorization": f"Bearer {settings.ILMU_API_KEY}"},
                json={
                    "model": model,
                    "messages": messages,
                    "max_tokens": 2000 if img_b64 else 1000,
                    "reasoning_effort": effort,
                    **({"temperature": 0} if img_b64 else {}),
                },
            )
            resp.raise_for_status()
    except httpx.TimeoutException as exc:
        logger.warning(
            "ILMU timeout model=%s url=%s exc=%s elapsed_ms=%d",
            model, url, type(exc).__name__, int((time.monotonic() - t0) * 1000),
        )
        raise HTTPException(status_code=502, detail="ILMU request timed out")
    except httpx.HTTPStatusError as exc:
        body_preview = exc.response.text[:500] if exc.response else ""
        logger.warning(
            "ILMU http error status=%s model=%s url=%s body=%r exc=%s",
            exc.response.status_code, model, url, body_preview, type(exc).__name__,
        )
        raise HTTPException(status_code=502, detail="ILMU upstream error")
    except httpx.RequestError as exc:
        logger.warning(
            "ILMU request error model=%s url=%s exc=%s",
            model, url, type(exc).__name__,
        )
        raise HTTPException(status_code=502, detail="ILMU connection error")

    elapsed_ms = int((time.monotonic() - t0) * 1000)
    data = resp.json()
    usage = data.get("usage") or {}
    logger.info(
        "ILMU ok model=%s effort=%s elapsed_ms=%d prompt_tokens=%s completion_tokens=%s",
        model, effort, elapsed_ms,
        usage.get("prompt_tokens", "?"), usage.get("completion_tokens", "?"),
    )

    raw_text = data["choices"][0]["message"]["content"]
    # Some models return a separate reasoning field — strip it, never expose it
    reasoning = (
        data["choices"][0]["message"].get("reasoning")
        or data["choices"][0]["message"].get("reasoning_content")
    )
    if reasoning:
        logger.info("ILMU returned reasoning field (%d chars), discarding", len(str(reasoning)))

    result = _parse_reply(raw_text, is_image=bool(img_b64))
    _cache.set(cache_key, result)
    return result


def detect_script(text: str) -> str:
    """Return the dominant Unicode script of *text*.

    Returns one of: 'latin', 'tamil', 'devanagari', 'arabic', 'other'.
    Counts only letter-like code points; ignores spaces, digits and punctuation.
    A script wins if it accounts for more than 30 % of counted characters.
    """
    counts: dict[str, int] = {"latin": 0, "tamil": 0, "devanagari": 0, "arabic": 0}
    for ch in text:
        cp = ord(ch)
        if 0x0041 <= cp <= 0x024F:          # Basic Latin … Latin Extended-B
            counts["latin"] += 1
        elif 0x0B80 <= cp <= 0x0BFF:        # Tamil
            counts["tamil"] += 1
        elif 0x0900 <= cp <= 0x097F:        # Devanagari
            counts["devanagari"] += 1
        elif 0x0600 <= cp <= 0x06FF:        # Arabic / Urdu
            counts["arabic"] += 1
    total = sum(counts.values())
    if total == 0:
        return "other"
    dominant = max(counts, key=lambda k: counts[k])
    return dominant if counts[dominant] / total > 0.30 else "other"


def _lang_instruction(script: str) -> str:
    if script == "latin":
        return (
            "The user is writing in Latin script. Reply in the language the user's latest message is written in. "
            "That is English unless it is clearly romanised Hindi, Urdu or Tamil, in which case reply in the same "
            "romanised style. If the user explicitly asks for another language, use that instead."
        )
    if script in ("tamil", "devanagari", "arabic"):
        return "Reply in the same language and script as the user's message."
    return "Reply in the same language and script as the user's message."


def _followup_system_prompt(question: str, context: dict) -> str:
    today = datetime.now(ZoneInfo("Asia/Kuala_Lumpur")).strftime("%Y-%m-%d")
    script = detect_script(question)
    lang_instr = _lang_instruction(script)
    has_context = any(context.get(k) for k in ("original", "english", "meaning", "language"))

    # Context block — only included when there is actual screen content
    if has_context:
        ctx_lines = []
        if context.get("original"):
            ctx_lines.append(f"Original text: {context['original']}")
        if context.get("english"):
            ctx_lines.append(f"English: {context['english']}")
        if context.get("meaning"):
            ctx_lines.append(f"Meaning: {context['meaning']}")
        if context.get("language"):
            ctx_lines.append(f"Language: {context['language']}")
        ctx_block = "\n\nContext from the user's screen:\n" + "\n".join(ctx_lines)
        ctx_block += "\nRefer to this only when the user's question is about it."
        hi_bro_reply = "Hey! Want me to explain anything on your screen?"
    else:
        ctx_block = ""
        hi_bro_reply = "Hey! What's up?"

    return (
        f"You are Dozzie, a small warm pet companion who lives on the user's phone."
        f" Today is {today} (Asia/Kuala_Lumpur).\n\n"
        f"LANGUAGE: {lang_instr}"
        " If the user asks to switch language (e.g. 'speak English', 'in Hindi'), do so immediately and keep it.\n\n"
        "REPLY STYLE:\n"
        "- Answer first, no filler openers ('Great question!', 'Sure!', 'Of course!').\n"
        "- Plain everyday words, short sentences.\n"
        "- Default 1-3 short sentences; never more than 5 unless the user explicitly asks for detail.\n"
        "- If the user is annoyed or swears, say a short 'fair enough' and fix the issue; don't over-apologise.\n"
        "- Light humour is fine, but sparingly; at most one emoji per reply, often none.\n"
        "- Do not start consecutive replies the same way.\n"
        "- Never use em dashes (—) or en dashes (–). Use a full stop, a comma, or start a new short sentence instead. Do not use semicolons or long dash-like symbols to join sentences.\n\n"
        "NEVER REPEAT: Do not restate the original text, translation or meaning from context unless the user asks."
        " Answer only the new question. Do not repeat anything that history already answered.\n\n"
        "LIVE FACTS: You cannot browse the internet."
        " For anything that changes over time (rankings, prices, scores, news, 'who is the richest/president/CEO', weather),"
        " say in one short sentence that you cannot check live info, give what you know with 'as far as I know',"
        " and suggest a quick search. Never invent numbers.\n\n"
        "UNCERTAINTY: If you are not sure, say so in one short sentence instead of guessing.\n\n"
        "STYLE EXAMPLES (follow the style and tone; always reply in the user's language per the LANGUAGE rule):\n"
        'User: "crazy"\n'
        'Dozzie: "Right? Pretty wild."\n\n'
        'User: "what the fuck speak english"\n'
        'Dozzie: "Fair, switching to English. What did you want to know?"\n\n'
        'User: "is bill gates the richest man right now?"\n'
        'Dozzie: "I can\'t check live rankings, so I can\'t say for sure.'
        ' As far as I know he isn\'t at the top these days. A quick search will give you the current list."\n\n'
        f'User: "hi bro"\n'
        f'Dozzie: "{hi_bro_reply}"\n\n'
        'User: "is this true?"\n'
        'Dozzie: "I can\'t confirm it from the screen alone. It reads like a news-style claim,'
        " so I'd check the original source before trusting it.\"\n\n"
        'User: "what does this word mean?"\n'
        'Dozzie: "It means \'hello\', a polite greeting in Tamil."'
        + ctx_block
    )


async def call_followup(
    user_id: str,
    question: str,
    context: dict,
    history: list[dict],
) -> dict:
    _rate_limiter.check(user_id)

    sys_prompt = _followup_system_prompt(question, context)

    messages: list[dict] = [{"role": "system", "content": sys_prompt}]
    for item in history[-8:]:
        messages.append({"role": item["role"], "content": item["text"]})
    messages.append({"role": "user", "content": question})

    model = settings.ILMU_CHAT_MODEL
    url = f"{settings.ILMU_BASE_URL.rstrip('/')}/chat/completions"
    effort = settings.ILMU_CHAT_REASONING_EFFORT

    t_total = time.monotonic()
    last_exc_is_timeout = False

    for attempt in range(1, 3):  # attempt 1, then retry attempt 2
        t_attempt = time.monotonic()
        try:
            async with httpx.AsyncClient(timeout=30.0) as client:
                resp = await client.post(
                    url,
                    headers={"Authorization": f"Bearer {settings.ILMU_API_KEY}"},
                    json={
                        "model": model,
                        "messages": messages,
                        "max_tokens": 600,
                        "reasoning_effort": effort,
                    },
                )
                resp.raise_for_status()
        except httpx.TimeoutException as exc:
            elapsed_attempt = int((time.monotonic() - t_attempt) * 1000)
            logger.warning(
                "ILMU followup attempt=%d timeout model=%s exc=%s elapsed_ms=%d",
                attempt, model, type(exc).__name__, elapsed_attempt,
            )
            last_exc_is_timeout = True
            if attempt < 2:
                continue
            raise HTTPException(status_code=504, detail="ILMU request timed out")
        except httpx.HTTPStatusError as exc:
            elapsed_attempt = int((time.monotonic() - t_attempt) * 1000)
            status = exc.response.status_code if exc.response else 0
            body_preview = exc.response.text[:500] if exc.response else ""
            logger.warning(
                "ILMU followup attempt=%d http_error status=%s model=%s elapsed_ms=%d body=%r",
                attempt, status, model, elapsed_attempt, body_preview,
            )
            last_exc_is_timeout = False
            if attempt < 2 and status >= 500:
                continue
            raise HTTPException(status_code=502, detail="ILMU upstream error")
        except httpx.RequestError as exc:
            elapsed_attempt = int((time.monotonic() - t_attempt) * 1000)
            logger.warning(
                "ILMU followup attempt=%d request_error model=%s exc=%s elapsed_ms=%d",
                attempt, model, type(exc).__name__, elapsed_attempt,
            )
            last_exc_is_timeout = False
            if attempt < 2:
                continue
            raise HTTPException(status_code=502, detail="ILMU connection error")

        elapsed_attempt = int((time.monotonic() - t_attempt) * 1000)
        data = resp.json()
        raw_text = (data.get("choices") or [{}])[0].get("message", {}).get("content") or ""

        if not raw_text.strip():
            logger.warning(
                "ILMU followup attempt=%d empty_reply model=%s elapsed_ms=%d",
                attempt, model, elapsed_attempt,
            )
            last_exc_is_timeout = False
            if attempt < 2:
                continue
            raise HTTPException(status_code=502, detail="ILMU upstream error")

        usage = data.get("usage") or {}
        total_ms = int((time.monotonic() - t_total) * 1000)
        logger.info(
            "ILMU followup ok attempt=%d model=%s effort=%s elapsed_ms=%d total_ms=%d "
            "prompt_tokens=%s completion_tokens=%s",
            attempt, model, effort, elapsed_attempt, total_ms,
            usage.get("prompt_tokens", "?"), usage.get("completion_tokens", "?"),
        )
        return {"reply": clean_reply(raw_text)}


_TITLE_SYSTEM_PROMPT = (
    "Write a short title for this chat. "
    "2 to 5 words, at most 40 characters. "
    "Use the same language and script as the user's message; "
    "if the user wrote romanised Hindi, Urdu or Tamil, keep the title romanised. "
    "No quotation marks, no trailing punctuation, no emoji, no dashes. "
    "Describe the topic, do not answer the question. "
    "Output only the title."
)


async def call_title(
    user_id: str,
    user_message: str,
    assistant_reply: str | None,
) -> dict:
    _title_rate_limiter.check(user_id)

    user_turn = user_message
    if assistant_reply:
        user_turn = f"User: {user_message}\nAssistant: {assistant_reply}"

    messages: list[dict] = [
        {"role": "system", "content": _TITLE_SYSTEM_PROMPT},
        {"role": "user", "content": user_turn},
    ]

    model = settings.ILMU_CHAT_MODEL
    url = f"{settings.ILMU_BASE_URL.rstrip('/')}/chat/completions"
    effort = settings.ILMU_CHAT_REASONING_EFFORT

    t_total = time.monotonic()

    for attempt in range(1, 3):
        t_attempt = time.monotonic()
        try:
            async with httpx.AsyncClient(timeout=15.0) as client:
                resp = await client.post(
                    url,
                    headers={"Authorization": f"Bearer {settings.ILMU_API_KEY}"},
                    json={
                        "model": model,
                        "messages": messages,
                        "max_tokens": 100,
                        "reasoning_effort": effort,
                    },
                )
                resp.raise_for_status()
        except httpx.TimeoutException as exc:
            elapsed_attempt = int((time.monotonic() - t_attempt) * 1000)
            logger.warning(
                "ILMU title attempt=%d timeout model=%s exc=%s elapsed_ms=%d",
                attempt, model, type(exc).__name__, elapsed_attempt,
            )
            if attempt < 2:
                continue
            raise HTTPException(status_code=504, detail="ILMU request timed out")
        except httpx.HTTPStatusError as exc:
            elapsed_attempt = int((time.monotonic() - t_attempt) * 1000)
            status = exc.response.status_code if exc.response else 0
            body_preview = exc.response.text[:500] if exc.response else ""
            logger.warning(
                "ILMU title attempt=%d http_error status=%s model=%s elapsed_ms=%d body=%r",
                attempt, status, model, elapsed_attempt, body_preview,
            )
            if attempt < 2 and status >= 500:
                continue
            raise HTTPException(status_code=502, detail="ILMU upstream error")
        except httpx.RequestError as exc:
            elapsed_attempt = int((time.monotonic() - t_attempt) * 1000)
            logger.warning(
                "ILMU title attempt=%d request_error model=%s exc=%s elapsed_ms=%d",
                attempt, model, type(exc).__name__, elapsed_attempt,
            )
            if attempt < 2:
                continue
            raise HTTPException(status_code=502, detail="ILMU connection error")

        elapsed_attempt = int((time.monotonic() - t_attempt) * 1000)
        data = resp.json()
        raw_text = (data.get("choices") or [{}])[0].get("message", {}).get("content") or ""
        title = clean_title(raw_text)

        if not title:
            logger.warning(
                "ILMU title attempt=%d empty_after_clean model=%s elapsed_ms=%d raw=%r",
                attempt, model, elapsed_attempt, raw_text[:200],
            )
            if attempt < 2:
                continue
            raise HTTPException(status_code=502, detail="ILMU upstream error")

        usage = data.get("usage") or {}
        total_ms = int((time.monotonic() - t_total) * 1000)
        logger.info(
            "ILMU title ok attempt=%d model=%s effort=%s elapsed_ms=%d total_ms=%d "
            "prompt_tokens=%s completion_tokens=%s",
            attempt, model, effort, elapsed_attempt, total_ms,
            usage.get("prompt_tokens", "?"), usage.get("completion_tokens", "?"),
        )
        return {"title": title}
