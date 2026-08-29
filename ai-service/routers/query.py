import logging

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel

from services.rag_graph import rag_graph

logger = logging.getLogger(__name__)

router = APIRouter()


class QueryRequest(BaseModel):
    question: str
    workspace_id: str


class Source(BaseModel):
    file_id: str
    chunk_index: int
    text: str


class QueryResponse(BaseModel):
    answer: str
    sources: list[Source]


@router.post("/internal/query", response_model=QueryResponse)
def query(req: QueryRequest):
    try:
        result = rag_graph.invoke({
            "question": req.question,
            "workspace_id": req.workspace_id,
            "tool_calls_made": [],
            "retrieved_chunks": [],
            "answer": "",
            "sources": [],
        })
    except RuntimeError as e:
        logger.error("RAG pipeline RuntimeError: %s", e)
        raise HTTPException(status_code=502, detail="AI service temporarily unavailable")
    except Exception as e:
        logger.error("RAG pipeline unexpected error: %s", e)
        raise HTTPException(status_code=503, detail="AI service temporarily unavailable")

    return QueryResponse(answer=result["answer"], sources=result["sources"])