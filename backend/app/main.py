import logging

from fastapi import FastAPI

from app.routers import auth, ask

# Emit INFO (and above) from all app.* loggers to the console.
# Uses a simple format so it sits alongside uvicorn's own output without
# duplicating uvicorn's configuration or its access-log lines.
_handler = logging.StreamHandler()
_handler.setFormatter(logging.Formatter("%(asctime)s %(name)s %(levelname)s %(message)s"))
logging.getLogger("app").setLevel(logging.INFO)
logging.getLogger("app").addHandler(_handler)

app = FastAPI(title="Dozzie API")

app.include_router(auth.router)
app.include_router(ask.router)


@app.get("/health")
def health():
    """Quick check that the server is running.
    Visit http://localhost:8000/health in a browser to confirm."""
    return {"status": "ok"}
