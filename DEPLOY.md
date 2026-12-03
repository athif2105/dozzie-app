# Deploying Dozzie Backend on Render

## One-time setup

1. Push this repo to GitHub (already done if you can read this).
2. Go to https://dashboard.render.com → **New** → **Blueprint** → connect your GitHub repo.
   Render reads `render.yaml` and creates both the web service (`dozzie-api`) and the
   Postgres database (`dozzie-db`) automatically.

## Env vars you must set manually in the Render dashboard

Navigate to the `dozzie-api` service → **Environment** and set these four secrets
(they are marked `sync: false` in `render.yaml` so Render never stores them in the YAML):

| Key | Where to get the value |
|-----|------------------------|
| `JWT_SECRET` | Generate locally: `python -c "import secrets; print(secrets.token_hex(32))"` |
| `GOOGLE_CLIENT_ID` | Google Cloud Console → your OAuth 2.0 Web Client ID |
| `ILMU_API_KEY` | Your ILMU / YTL AI Labs API key |
| `ILMU_BASE_URL` | Your ILMU base URL (must end with `/v1`) |

`DATABASE_URL` is wired automatically from the `dozzie-db` database — do not set it by hand.

## Optional tuning

| Key | Default | Notes |
|-----|---------|-------|
| `ILMU_VISION_MODEL` | `ilmu-glm-5.3-flash` | Change if the model name changes |
| `ILMU_CHAT_MODEL` | `ilmu-glm-5.3-flash` | As above |
| `ILMU_REASONING_EFFORT` | `low` | `high` / `max` for better accuracy |
| `DEBUG_SAVE_IMAGES` | `false` | Never turn on in production |

## Notes

- The start command runs `alembic upgrade head` before uvicorn starts, so the database
  schema is always up to date on each deploy.
- The free Render Postgres database is deleted after 90 days of inactivity; upgrade to a
  paid plan for persistent storage.
- The free web service spins down after 15 minutes of inactivity; the `/health` endpoint
  is set as the health-check path so Render can ping it to confirm the service is up.
