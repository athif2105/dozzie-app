"""
Smoke-test the ILMU API.

Default: runs a text-only request and a small generated-image request.
With --image PATH: sends that file as the vision payload and prints
  'original' and 'english' from the JSON reply.

Never prints the API key.

Usage (from backend/):
    python scripts/ilmu_check.py
    python scripts/ilmu_check.py --image /path/to/crop.jpg
"""
import argparse
import base64
import sys
from io import BytesIO

from dotenv import load_dotenv
load_dotenv()

import httpx
from PIL import Image

sys.path.insert(0, ".")
from app.config import settings  # noqa: E402

BASE = settings.ILMU_BASE_URL.rstrip("/")
URL = f"{BASE}/chat/completions"
HEADERS = {"Authorization": f"Bearer {settings.ILMU_API_KEY}"}


def _post(model: str, messages: list, temperature: int | None = None) -> dict | None:
    body: dict = {"model": model, "messages": messages, "max_tokens": 200}
    if temperature is not None:
        body["temperature"] = temperature
    try:
        resp = httpx.post(URL, headers=HEADERS, json=body, timeout=30)
        try:
            return resp.json()["choices"][0]["message"]["content"]
        except Exception:
            return resp.text[:400]
    except Exception as exc:
        print(f"  ERROR: {type(exc).__name__}: {exc}")
        return None


def _small_jpeg_b64() -> str:
    buf = BytesIO()
    Image.new("RGB", (64, 64), color=(200, 100, 50)).save(buf, format="JPEG")
    return base64.b64encode(buf.getvalue()).decode()


def _file_jpeg_b64(path: str) -> str:
    img = Image.open(path)
    w, h = img.size
    long_edge = max(w, h)
    if long_edge > 1280:
        scale = 1280 / long_edge
        img = img.resize((int(w * scale), int(h * scale)), Image.LANCZOS)
    buf = BytesIO()
    img.convert("RGB").save(buf, format="JPEG", quality=90)
    return base64.b64encode(buf.getvalue()).decode()


def run_defaults() -> None:
    print("=== text-only (chat model) ===")
    content = _post(
        settings.ILMU_CHAT_MODEL,
        [
            {"role": "system", "content": "You are a helpful assistant."},
            {"role": "user", "content": "Say hello in one sentence."},
        ],
    )
    print(f"  model={settings.ILMU_CHAT_MODEL}")
    print(f"  reply : {str(content)[:200]!r}")

    print("\n=== image (vision model) ===")
    img_b64 = _small_jpeg_b64()
    content = _post(
        settings.ILMU_VISION_MODEL,
        [
            {"role": "system", "content": "Describe this image briefly."},
            {
                "role": "user",
                "content": [
                    {"type": "image_url", "image_url": {"url": f"data:image/jpeg;base64,{img_b64}"}},
                    {"type": "text", "text": "What colour is this?"},
                ],
            },
        ],
        temperature=0,
    )
    print(f"  model={settings.ILMU_VISION_MODEL}")
    print(f"  reply : {str(content)[:200]!r}")


def run_image(path: str) -> None:
    import json as _json

    print(f"=== vision check: {path} ===")
    img_b64 = _file_jpeg_b64(path)
    sys_prompt = (
        "Only transcribe text that is actually visible in the image, exactly as written. "
        "Never invent or guess words. "
        "If part of the text is unclear or cut off, say so in 'reply' and transcribe only what you can read. "
        "Ignore like counts, icons and UI elements. "
        "Translate the transcribed text to English, then explain its meaning, slang and tone briefly. "
        'Return JSON: {"original": "...", "english": "...", "meaning": "...", "reply": "..."}'
    )
    raw = _post(
        settings.ILMU_VISION_MODEL,
        [
            {"role": "system", "content": sys_prompt},
            {
                "role": "user",
                "content": [
                    {"type": "image_url", "image_url": {"url": f"data:image/jpeg;base64,{img_b64}"}},
                ],
            },
        ],
        temperature=0,
    )
    print(f"  model={settings.ILMU_VISION_MODEL}")
    try:
        parsed = _json.loads(raw)
        print(f"  original : {parsed.get('original', '(missing)')!r}")
        print(f"  english  : {parsed.get('english', '(missing)')!r}")
        print(f"  meaning  : {parsed.get('meaning', '(missing)')!r}")
        print(f"  reply    : {parsed.get('reply', '(missing)')!r}")
    except Exception:
        print(f"  raw reply: {str(raw)[:400]!r}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--image", metavar="PATH", help="Path to a JPEG/PNG to send as the vision payload")
    args = parser.parse_args()

    if args.image:
        run_image(args.image)
    else:
        run_defaults()
