import logging
from fastapi import FastAPI
from qdrant_client import QdrantClient
from config import settings
from routers import extraction

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("ai-service")

app = FastAPI(title="AI Workspace - AI Service")
app.include_router(extraction.router)

@app.on_event("startup")
def startup_check():
    masked_key = (settings.minio_access_key[:2] + "***") if settings.minio_access_key else "MISSING"
    logger.info(f"MinIO creds loaded: endpoint={settings.minio_endpoint}, bucket={settings.minio_bucket}, access_key={masked_key}")

@app.get("/health")
def health():
    qdrant_status = "unreachable"
    try:
        client = QdrantClient(url=settings.qdrant_url)
        client.get_collections()
        qdrant_status = "reachable"
    except Exception as e:
        logger.warning(f"Qdrant health check failed: {e}")
    return {"status": "ok", "qdrant": qdrant_status}