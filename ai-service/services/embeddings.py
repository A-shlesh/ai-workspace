from google import genai
from google.genai.types import EmbedContentConfig
from fastapi import HTTPException
from config import settings
import logging

logger = logging.getLogger("ai-service")
_client = genai.Client(api_key=settings.gemini_api_key)

def embed_texts(texts: list[str]) -> list[list[float]]:
    if not texts:
        raise HTTPException(status_code=422, detail="No text extracted from file — nothing to embed")

    try:
        response = _client.models.embed_content(
            model="gemini-embedding-001",
            contents=texts,
            config=EmbedContentConfig(task_type="RETRIEVAL_DOCUMENT"),
        )
        return [e.values for e in response.embeddings]
    except Exception as e:
        logger.error(f"Gemini embedding failed: {e}")
        msg = str(e).lower()
        if "quota" in msg or "rate" in msg:
            raise HTTPException(status_code=429, detail="Gemini rate limit hit")
        if "api key" in msg or "unauthenticated" in msg or "permission" in msg:
            raise HTTPException(status_code=502, detail="Gemini API key invalid")
        raise HTTPException(status_code=503, detail=f"Embedding service unavailable: {e}")