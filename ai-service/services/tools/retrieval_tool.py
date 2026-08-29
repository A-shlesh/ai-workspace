from typing import Any, Dict, List

from google import genai
from qdrant_client import QdrantClient
from qdrant_client.models import Filter, FieldCondition, MatchValue

from config import settings

TOP_K = 5

client = genai.Client(api_key=settings.gemini_api_key)
qdrant = QdrantClient(url=settings.qdrant_url)


def retrieve_context(question: str, workspace_id: str) -> List[Dict[str, Any]]:
    embed_resp = client.models.embed_content(
        model="gemini-embedding-001",
        contents=question,
    )
    query_vector = embed_resp.embeddings[0].values

    results = qdrant.query_points(
        collection_name="documents",
        query=query_vector,
        query_filter=Filter(
            must=[FieldCondition(key="workspace_id", match=MatchValue(value=workspace_id))]
        ),
        limit=TOP_K,
    ).points

    return [
        {
            "file_id": r.payload["file_id"],
            "chunk_index": r.payload["chunk_index"],
            "text": r.payload["text"],
        }
        for r in results
    ]