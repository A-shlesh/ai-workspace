from typing import TypedDict, List, Dict, Any
from langgraph.graph import StateGraph, END
from google import genai
from google.genai import types
from qdrant_client import QdrantClient
from qdrant_client.models import Filter, FieldCondition, MatchValue

from config import settings

TOP_K = 5  

client = genai.Client(api_key=settings.gemini_api_key)
qdrant = QdrantClient(url=settings.qdrant_url)


class RagState(TypedDict):
    question: str
    workspace_id: str
    retrieved_chunks: List[Dict[str, Any]]
    answer: str
    sources: List[Dict[str, Any]]


def retrieve_node(state: RagState) -> RagState:
    embed_resp = client.models.embed_content(
        model="gemini-embedding-001",
        contents=state["question"],
    )
    query_vector = embed_resp.embeddings[0].values

    results = qdrant.query_points(
        collection_name="documents",
        query=query_vector,
        query_filter=Filter(
            must=[FieldCondition(key="workspace_id", match=MatchValue(value=state["workspace_id"]))]
        ),
        limit=TOP_K,
    ).points

    chunks = [
        {
            "file_id": r.payload["file_id"],
            "chunk_index": r.payload["chunk_index"],
            "text": r.payload["text"],
        }
        for r in results
    ]
    state["retrieved_chunks"] = chunks
    return state


def generate_node(state: RagState) -> RagState:
    chunks = state["retrieved_chunks"]

    if not chunks:
        state["answer"] = "No relevant context was found in this workspace to answer the question."
        state["sources"] = []
        return state

    context = "\n\n".join(f"[{i}] {c['text']}" for i, c in enumerate(chunks))
    prompt = (
        "Answer the question using only the context below. "
        "If the context doesn't contain the answer, say so.\n\n"
        f"Context:\n{context}\n\nQuestion: {state['question']}"
    )

    try:
        resp = client.models.generate_content(
            model="gemini-3.6-flash",
            contents=prompt,
        )
        state["answer"] = resp.text
    except Exception as e:
        raise RuntimeError(f"Gemini generation failed: {e}") from e

    state["sources"] = chunks
    return state


graph_builder = StateGraph(RagState)
graph_builder.add_node("retrieve", retrieve_node)
graph_builder.add_node("generate", generate_node)
graph_builder.set_entry_point("retrieve")
graph_builder.add_edge("retrieve", "generate")
graph_builder.add_edge("generate", END)

rag_graph = graph_builder.compile()  # compiled once, reused across requests