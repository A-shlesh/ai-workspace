import json
import logging

from fastapi import APIRouter, HTTPException
from fastapi.responses import StreamingResponse
from pydantic import BaseModel

from config import settings
from google import genai
from services.rag_graph import (
    rag_graph, agent_node, route_after_agent,
    retrieve_node, summarize_node, edit_node,
)

logger = logging.getLogger(__name__)
router = APIRouter()
stream_client = genai.Client(api_key=settings.gemini_api_key)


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
    response_type: str


@router.post("/internal/query", response_model=QueryResponse)
def query(req: QueryRequest):
    logger.info("Query received: workspace_id=%s, question_len=%d", req.workspace_id, len(req.question))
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

    logger.info("Query answered: workspace_id=%s, response_type=%s, source_count=%d",
                req.workspace_id, result.get("response_type", "direct"), len(result["sources"]))

    return QueryResponse(
        answer=result["answer"],
        sources=result["sources"],
        response_type=result.get("response_type", "direct"),
    )


def _sse(payload: dict) -> str:
    return f"data: {json.dumps(payload)}\n\n"


async def _stream_events(req: QueryRequest):
    logger.info("Stream query received: workspace_id=%s, question_len=%d", req.workspace_id, len(req.question))
    state = {
        "question": req.question,
        "workspace_id": req.workspace_id,
        "tool_calls_made": [],
        "retrieved_chunks": [],
        "answer": "",
        "sources": [],
    }
    try:
        state = agent_node(state)
        route = route_after_agent(state)
        logger.info("Agent routed request: workspace_id=%s, route=%s", req.workspace_id, route)

        if route == "retrieve":
            state = retrieve_node(state)
            response_type = "retrieve"
        elif route == "summarize":
            state = summarize_node(state)
            response_type = "summarize"
        elif route == "edit":
            state = edit_node(state)
            response_type = "edit"
        else:
            response_type = "direct"

            edit_result = state.get("edit_result")
            if not edit_result:
                answer = "I couldn't find a document in this workspace matching that edit request."
                yield _sse({"type": "token", "content": answer})
                yield _sse({"type": "done", "response_type": "edit", "answer": answer,
                            "sources": [], "edit_metadata": None})
                return
            answer = (f"{edit_result['change_summary']} A new version has been saved "
                      f"(file_id: {edit_result['new_file_id']}) and is being re-indexed.")
            sources = [{"file_id": edit_result["new_file_id"], "chunk_index": 0,
                        "text": edit_result["change_summary"]}]
            yield _sse({"type": "sources", "sources": sources})
            yield _sse({"type": "token", "content": answer})
            yield _sse({"type": "done", "response_type": "edit", "answer": answer,
                        "sources": sources, "edit_metadata": edit_result})
            return

        if response_type == "summarize":
            summary_result = state.get("summary_result") or {}
            summary = summary_result.get("summary", "")
            if not summary:
                answer = "There is nothing to summarize in this workspace yet."
                yield _sse({"type": "token", "content": answer})
                yield _sse({"type": "done", "response_type": "summarize", "answer": answer,
                            "sources": [], "edit_metadata": None})
                return
            sources = summary_result.get("sources", [])
            yield _sse({"type": "sources", "sources": sources})
            yield _sse({"type": "token", "content": summary})
            yield _sse({"type": "done", "response_type": "summarize", "answer": summary,
                        "sources": sources, "edit_metadata": None})
            return

        chunks = state.get("retrieved_chunks", [])
        if response_type == "retrieve" and not chunks:
            answer = "No relevant context was found in this workspace to answer the question."
            yield _sse({"type": "sources", "sources": []})
            yield _sse({"type": "token", "content": answer})
            yield _sse({"type": "done", "response_type": "retrieve", "answer": answer,
                        "sources": [], "edit_metadata": None})
            return

        yield _sse({"type": "sources", "sources": chunks})

        if chunks:
            context = "\n\n".join(f"[{i}] {c['text']}" for i, c in enumerate(chunks))
            prompt = (
                "Answer the question using only the context below. "
                "If the context doesn't contain the answer, say so.\n\n"
                f"Context:\n{context}\n\nQuestion: {req.question}"
            )
        else:
            prompt = req.question

        logger.info("Gemini generation started: workspace_id=%s, response_type=%s, context_chunks=%d",
                    req.workspace_id, response_type, len(chunks))

        full_answer = ""
        stream = await stream_client.aio.models.generate_content_stream(
            model="gemini-3.6-flash", contents=prompt
        )
        async for chunk in stream:
            if chunk.text:
                full_answer += chunk.text
                yield _sse({"type": "token", "content": chunk.text})

        logger.info("Gemini generation completed: workspace_id=%s, answer_len=%d", req.workspace_id, len(full_answer))

        yield _sse({"type": "done", "response_type": response_type, "answer": full_answer,
                    "sources": chunks, "edit_metadata": None})

    except RuntimeError as e:
        logger.error("RAG streaming RuntimeError: %s", e)
        yield _sse({"type": "error", "message": "AI service temporarily unavailable"})
    except Exception as e:
        logger.error("RAG streaming unexpected error: %s", e)
        yield _sse({"type": "error", "message": "AI service temporarily unavailable"})


@router.post("/internal/query/stream")
async def query_stream(req: QueryRequest):
    return StreamingResponse(_stream_events(req), media_type="text/event-stream")