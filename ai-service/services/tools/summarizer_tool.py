import logging
from typing import Any, Dict, List

from google import genai
from qdrant_client import QdrantClient
from qdrant_client.models import Filter, FieldCondition, MatchValue

from config import settings

logger = logging.getLogger(__name__)

MAX_CONTEXT_CHARS = 12000  # rough token-budget guard before hitting Gemini
SCROLL_BATCH_SIZE = 100

client = genai.Client(api_key=settings.gemini_api_key)
qdrant = QdrantClient(url=settings.qdrant_url)


def _fetch_all_chunks(workspace_id: str) -> List[Dict[str, Any]]:
    workspace_filter = Filter(
        must=[FieldCondition(key="workspace_id", match=MatchValue(value=workspace_id))]
    )
    chunks: List[Dict[str, Any]] = []
    offset = None
    while True:
        points, offset = qdrant.scroll(
            collection_name="documents",
            scroll_filter=workspace_filter,
            limit=SCROLL_BATCH_SIZE,
            offset=offset,
            with_payload=True,
        )
        chunks.extend(
            {
                "file_id": p.payload["file_id"],
                "chunk_index": p.payload["chunk_index"],
                "text": p.payload["text"],
            }
            for p in points
        )
        if offset is None:
            break
    return chunks


def summarize_workspace(question: str, workspace_id: str) -> Dict[str, Any]:
    """Returns {"summary": str, "sources": [{"file_id", "chunk_index", "text"}, ...]}.
    One source per file (first chunk seen, text truncated to 200 chars as an excerpt).
    Empty summary + empty sources means nothing to summarize (wrong/empty workspace)."""
    chunks = _fetch_all_chunks(workspace_id)
    if not chunks:
        logger.info("Workspace summarize: no chunks found, workspace_id=%s", workspace_id)
        return {"summary": "", "sources": []}

    chunks.sort(key=lambda c: (c["file_id"], c["chunk_index"]))

    context_parts: List[str] = []
    used_chars = 0
    seen_file_ids: List[str] = []
    representative_chunks: Dict[str, Dict[str, Any]] = {}  # first chunk seen per file_id
    for c in chunks:
        piece = f"[{c['file_id']}] {c['text']}"
        if used_chars + len(piece) > MAX_CONTEXT_CHARS:
            break
        context_parts.append(piece)
        used_chars += len(piece)
        if c["file_id"] not in seen_file_ids:
            seen_file_ids.append(c["file_id"])
            representative_chunks[c["file_id"]] = c

    prompt = (
        "Summarize the following workspace documents concisely, covering the "
        "main points across all files. Use the user's request for framing if relevant.\n\n"
        f"User request: {question}\n\n"
        f"Documents:\n{chr(10).join(context_parts)}"
    )

    try:
        resp = client.models.generate_content(
            model="gemini-3.6-flash",
            contents=prompt,
        )
        summary = resp.text
    except Exception as e:
        logger.error("Workspace summarize Gemini call failed: workspace_id=%s, error=%s", workspace_id, e)
        raise RuntimeError(f"Gemini summarization failed: {e}") from e

    logger.info("Workspace summarize completed: workspace_id=%s, files=%d", workspace_id, len(seen_file_ids))

    sources = [
        {
            "file_id": fid,
            "chunk_index": representative_chunks[fid]["chunk_index"],
            "text": representative_chunks[fid]["text"][:200],  
        }
        for fid in seen_file_ids
    ]
    return {"summary": summary, "sources": sources}

def summarize_conversation(messages: List[Dict[str, str]]) -> Dict[str, str]:
    """messages: [{"role": "user"|"assistant", "content": str}, ...] in chronological order.
    Takes most-recent messages first until MAX_CONTEXT_CHARS is hit, then restores chronological order."""
    if not messages:
        return {"summary": "Nothing to summarize yet."}

    selected: List[Dict[str, str]] = []
    used_chars = 0
    for m in reversed(messages):
        piece_len = len(m["content"]) + 20  
        if used_chars + piece_len > MAX_CONTEXT_CHARS:
            break
        selected.append(m)
        used_chars += piece_len
    selected.reverse()

    transcript = "\n".join(f"{m['role'].upper()}: {m['content']}" for m in selected)

    prompt = (
        "Summarize the following conversation concisely, capturing the main "
        "topics discussed and any conclusions or decisions reached.\n\n"
        f"Conversation:\n{transcript}"
    )

    try:
        resp = client.models.generate_content(
            model="gemini-3.6-flash",
            contents=prompt,
        )
        logger.info("Conversation summarize completed: message_count=%d, selected=%d", len(messages), len(selected))
        return {"summary": resp.text}
    except Exception as e:
        logger.error("Conversation summarize Gemini call failed: error=%s", e)
        raise RuntimeError(f"Gemini conversation summarization failed: {e}") from e