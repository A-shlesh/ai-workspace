from fastapi import APIRouter
from pydantic import BaseModel
from services.extraction_service import extract_and_chunk
from services.embeddings import embed_texts
from services.qdrant_service import upsert_chunks

router = APIRouter()

class IngestRequest(BaseModel):
    storage_key: str
    file_id: str
    workspace_id: str

@router.post("/internal/ingest")
def ingest(req: IngestRequest):
    chunks = extract_and_chunk(req.storage_key)
    vectors = embed_texts([c["text"] for c in chunks])
    upsert_chunks(req.file_id, req.workspace_id, chunks, vectors)
    return {"file_id": req.file_id, "chunks_ingested": len(chunks)}