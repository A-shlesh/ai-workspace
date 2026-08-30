import uuid
from typing import Any, Dict, Optional

from google import genai

from config import settings
from services.tools.retrieval_tool import retrieve_context
from services.extraction_service import extract_full_text, upload_object
from services import spring_client

client = genai.Client(api_key=settings.gemini_api_key)

CHANGE_SCOPE_PROMPT = (
    "Decide whether the following edit instruction targets a small section/typo/paragraph "
    "of a document (SECTION) or requires rewriting the entire document (FULL). "
    "Reply with exactly one word: SECTION or FULL.\n\nInstruction: {question}"
)


def _decide_scope(question: str) -> str:
    try:
        resp = client.models.generate_content(
            model="gemini-3.6-flash",
            contents=CHANGE_SCOPE_PROMPT.format(question=question),
        )
    except Exception as e:
        raise RuntimeError(f"Gemini scope decision failed: {e}") from e
    verdict = (resp.text or "").strip().upper()
    return "full" if "FULL" in verdict else "section"


def _resolve_target_file(question: str, workspace_id: str) -> Optional[str]:
    chunks = retrieve_context(question, workspace_id)
    if not chunks:
        return None
    return chunks[0]["file_id"]  # top retrieval hit = most-relevant file


def edit_document(question: str, workspace_id: str) -> Optional[Dict[str, Any]]:
    """Returns {new_file_id, original_file_id, scope, change_summary}.
    Returns None (clean, no leak) if no file could be resolved, or the resolved
    file doesn't belong to workspace_id. Raises RuntimeError only for Gemini/
    upstream failures — those become a clean 502 at the route layer."""

    file_id = _resolve_target_file(question, workspace_id)
    if file_id is None:
        return None

    file_meta = spring_client.get_file(file_id, workspace_id)
    if file_meta is None:
        return None  # not found, or belongs to a different workspace — reject cleanly

    storage_key = file_meta["storage_key"]
    original_filename = file_meta["original_filename"]
    content_type = file_meta.get("content_type")

    scope = _decide_scope(question)
    full_text = extract_full_text(storage_key, content_type)

    if scope == "section":
        relevant = [c for c in retrieve_context(question, workspace_id) if c["file_id"] == file_id]
        if not relevant:
            return None
        target_chunk = relevant[0]["text"]
        rewrite_prompt = (
            "Rewrite ONLY the following excerpt according to the instruction, and reply "
            "with just the rewritten excerpt, nothing else.\n\n"
            f"Instruction: {question}\n\nExcerpt:\n{target_chunk}"
        )
        try:
            resp = client.models.generate_content(model="gemini-3.6-flash", contents=rewrite_prompt)
        except Exception as e:
            raise RuntimeError(f"Gemini section rewrite failed: {e}") from e
        new_excerpt = resp.text.strip()

        if target_chunk in full_text:
            new_content = full_text.replace(target_chunk, new_excerpt, 1)
        else:
            # extraction drift (rare) — append clearly-marked rather than silently corrupt
            new_content = full_text + f"\n\n[Revised section]\n{new_excerpt}"
        change_summary = f"Rewrote a section of '{original_filename}' per: {question}"
    else:
        rewrite_prompt = (
            "Rewrite the entire document below according to the instruction. Reply with "
            "just the rewritten document text, nothing else.\n\n"
            f"Instruction: {question}\n\nDocument:\n{full_text}"
        )
        try:
            resp = client.models.generate_content(model="gemini-3.6-flash", contents=rewrite_prompt)
        except Exception as e:
            raise RuntimeError(f"Gemini full regeneration failed: {e}") from e
        new_content = resp.text.strip()
        change_summary = f"Rewrote all of '{original_filename}' per: {question}"

    base_name = original_filename.rsplit(".", 1)[0]
    new_storage_key = f"{workspace_id}/{uuid.uuid4()}-edited-{base_name}.txt"

    try:
        upload_object(new_storage_key, new_content.encode("utf-8"), "text/plain")
    except Exception as e:
        raise RuntimeError(f"New version upload failed: {e}") from e

    new_file = spring_client.create_file_version(
        workspace_id=workspace_id,
        parent_file_id=file_id,
        storage_key=new_storage_key,
        original_filename=f"{base_name}-edited.txt",
        content_type="text/plain",
        size_bytes=len(new_content.encode("utf-8")),
    )

    return {
        "new_file_id": new_file["id"],
        "original_file_id": file_id,
        "scope": scope,
        "change_summary": change_summary,
    }