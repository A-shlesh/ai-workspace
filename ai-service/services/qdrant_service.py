import uuid
from qdrant_client import QdrantClient
from qdrant_client.models import VectorParams, Distance, PointStruct
from config import settings

_client = QdrantClient(url=settings.qdrant_url)

def ensure_collection():
    if not _client.collection_exists(settings.qdrant_collection):
        _client.create_collection(
            collection_name=settings.qdrant_collection,
            vectors_config=VectorParams(size=settings.embedding_dim, distance=Distance.COSINE),
        )

def _point_id(file_id: str, chunk_index: int) -> str:
    return str(uuid.uuid5(uuid.NAMESPACE_DNS, f"{file_id}:{chunk_index}"))

def upsert_chunks(file_id: str, workspace_id: str, chunks: list[dict], vectors: list[list[float]]):
    points = [
        PointStruct(
            id=_point_id(file_id, c["chunk_index"]),
            vector=vectors[i],
            payload={
                "file_id": file_id,
                "workspace_id": workspace_id,
                "chunk_index": c["chunk_index"],
                "text": c["text"],
            },
        )
        for i, c in enumerate(chunks)
    ]
    _client.upsert(collection_name=settings.qdrant_collection, points=points)