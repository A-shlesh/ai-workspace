from fastapi import APIRouter, HTTPException
from pydantic import BaseModel

from services.rag_graph import rag_graph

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
            "retrieved_chunks": [],
            "answer": "",
            "sources": [],
        })
    except RuntimeError as e:
        raise HTTPException(status_code=502, detail=str(e))
    except Exception as e:
        raise HTTPException(status_code=503, detail=f"RAG pipeline unavailable: {e}")

    return QueryResponse(answer=result["answer"], sources=result["sources"])