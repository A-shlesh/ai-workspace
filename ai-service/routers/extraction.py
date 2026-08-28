from fastapi import APIRouter
from pydantic import BaseModel

from services.extraction_service import extract_and_chunk

router = APIRouter(prefix="/internal", tags=["extraction"])


class ExtractRequest(BaseModel):
    storage_key: str
    content_type: str | None = None


class Chunk(BaseModel):
    chunk_index: int
    text: str


class ExtractResponse(BaseModel):
    chunks: list[Chunk]
    total_chunks: int


@router.post("/extract", response_model=ExtractResponse)
def extract(req: ExtractRequest) -> ExtractResponse:
    chunks = extract_and_chunk(req.storage_key, req.content_type)
    return ExtractResponse(chunks=chunks, total_chunks=len(chunks))