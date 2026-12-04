from typing import Literal

from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field

from app.dependencies import get_current_user_id
from app.services.ask import call_followup, call_ilmu

router = APIRouter(tags=["ask"])


class _HistoryItem(BaseModel):
    role: str
    content: str


class AskRequest(BaseModel):
    question: str | None = None
    image_base64: str | None = None
    history: list[_HistoryItem] = Field(default_factory=list, max_length=6)


@router.post("/ask")
async def ask(
    body: AskRequest,
    user_id: str = Depends(get_current_user_id),
):
    history = [{"role": h.role, "content": h.content} for h in body.history[:6]]
    return await call_ilmu(user_id, body.question, body.image_base64, history)


# ── /ask/followup ─────────────────────────────────────────────────────────────

class _FollowupHistoryItem(BaseModel):
    role: Literal["user", "assistant"]
    text: str


class _FollowupContext(BaseModel):
    original: str = ""
    english: str = ""
    meaning: str = ""
    language: str = ""


class FollowupRequest(BaseModel):
    question: str = Field(..., min_length=1, max_length=1000)
    context: _FollowupContext = Field(default_factory=_FollowupContext)
    history: list[_FollowupHistoryItem] = Field(default_factory=list)


@router.post("/ask/followup")
async def ask_followup(
    body: FollowupRequest,
    user_id: str = Depends(get_current_user_id),
):
    history = [{"role": h.role, "text": h.text} for h in body.history[-8:]]
    return await call_followup(user_id, body.question, body.context.model_dump(), history)
