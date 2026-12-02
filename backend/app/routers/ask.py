from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field

from app.dependencies import get_current_user_id
from app.services.ask import call_ilmu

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
