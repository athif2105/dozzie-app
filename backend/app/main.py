from fastapi import FastAPI

from app.routers import auth

app = FastAPI(title="Dozzie API")

app.include_router(auth.router)


@app.get("/health")
def health():
    """Quick check that the server is running.
    Visit http://localhost:8000/health in a browser to confirm."""
    return {"status": "ok"}
