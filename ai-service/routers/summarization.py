import logging
from typing import List

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel

from services.tools.summarizer_tool import summarize_conversation

logger = logging.getLogger(__name__)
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
    logger.info("Conversation summarize requested: message_count=%d", len(request.messages))
    try:
        result = summarize_conversation([m.model_dump() for m in request.messages])
        return SummarizeConversationResponse(summary=result["summary"])
    except RuntimeError as e:
        logger.error("Conversation summarize failed: %s", e)
        raise HTTPException(status_code=502, detail="Summarization service unavailable")