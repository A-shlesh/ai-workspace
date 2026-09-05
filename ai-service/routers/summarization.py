from typing import List

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel

from services.tools.summarizer_tool import summarize_conversation

router = APIRouter()


class ConversationMessage(BaseModel):
    role: str
    content: str


class SummarizeConversationRequest(BaseModel):
    messages: List[ConversationMessage]


class SummarizeConversationResponse(BaseModel):
    summary: str


@router.post("/internal/summarize-conversation", response_model=SummarizeConversationResponse)
def summarize_conversation_endpoint(request: SummarizeConversationRequest):
    try:
        result = summarize_conversation([m.model_dump() for m in request.messages])
        return SummarizeConversationResponse(summary=result["summary"])
    except RuntimeError as e:
        raise HTTPException(status_code=502, detail="Summarization service unavailable")