"""
Smoke-test the ILMU API: one text-only request and one with a small generated image.
Prints only: HTTP status, model name, first 200 chars of the reply.
Never prints the API key.

Usage (from backend/):
    python scripts/ilmu_check.py
"""
import base64
import sys
from io import BytesIO

# Load .env before importing settings
from dotenv import load_dotenv
load_dotenv()

import httpx
from PIL import Image

sys.path.insert(0, ".")
from app.config import settings  # noqa: E402

BASE = settings.ILMU_BASE_URL.rstrip("/")
URL = f"{BASE}/chat/completions"
HEADERS = {"Authorization": f"Bearer {settings.ILMU_API_KEY}"}


def _post(model: str, messages: list) -> None:
    try:
        resp = httpx.post(
            URL,
            headers=HEADERS,
            json={"model": model, "messages": messages, "max_tokens": 100},
            timeout=30,
        )
        content = ""
        try:
            content = resp.json()["choices"][0]["message"]["content"][:200]
        except Exception:
            content = resp.text[:200]
        print(f"  status={resp.status_code}  model={model}")
        print(f"  reply : {content!r}")
    except Exception as exc:
        print(f"  ERROR: {type(exc).__name__}: {exc}")


def _small_jpeg_b64() -> str:
    buf = BytesIO()
    Image.new("RGB", (64, 64), color=(200, 100, 50)).save(buf, format="JPEG")
    return base64.b64encode(buf.getvalue()).decode()


print("=== text-only (chat model) ===")
_post(
    settings.ILMU_CHAT_MODEL,
    [
        {"role": "system", "content": "You are a helpful assistant."},
        {"role": "user", "content": "Say hello in one sentence."},
    ],
)

print("\n=== image (vision model) ===")
img_b64 = _small_jpeg_b64()
_post(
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
)
