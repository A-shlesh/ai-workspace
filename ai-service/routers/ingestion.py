import logging

from fastapi import APIRouter
from pydantic import BaseModel
from services.extraction_service import extract_and_chunk
from services.embeddings import embed_texts
from services.qdrant_service import upsert_chunks

logger = logging.getLogger(__name__)
router = APIRouter()

class IngestRequest(BaseModel):
    storage_key: str
    file_id: str
    workspace_id: str

@router.post("/internal/ingest")
def ingest(req: IngestRequest):
    logger.info("Ingestion started: file_id=%s, workspace_id=%s", req.file_id, req.workspace_id)
    chunks = extract_and_chunk(req.storage_key)
    vectors = embed_texts([c["text"] for c in chunks])
    upsert_chunks(req.file_id, req.workspace_id, chunks, vectors)
    logger.info("Ingestion completed: file_id=%s, workspace_id=%s, chunks=%d", req.file_id, req.workspace_id, len(chunks))
    return {"file_id": req.file_id, "chunks_ingested": len(chunks)}