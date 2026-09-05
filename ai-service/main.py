import logging
from fastapi import FastAPI
from fastapi.responses import JSONResponse
from qdrant_client import QdrantClient
from google import genai
from config import settings
from routers import extraction
from services.qdrant_service import ensure_collection
from routers import ingestion
from routers import query as query_router
from routers import summarization
from logging_config import configure_logging
from middleware import RequestIdMiddleware

configure_logging()
logger = logging.getLogger("ai-service")

app = FastAPI(title="AI Workspace - AI Service")
app.add_middleware(RequestIdMiddleware)
app.include_router(extraction.router)
app.on_event("startup")(ensure_collection)
app.include_router(ingestion.router)
app.include_router(query_router.router)
app.include_router(summarization.router)


@app.on_event("startup")
def startup_check():
    masked_key = (settings.minio_access_key[:2] + "***") if settings.minio_access_key else "MISSING"
    logger.info(f"MinIO creds loaded: endpoint={settings.minio_endpoint}, bucket={settings.minio_bucket}, access_key={masked_key}")
    if not settings.gemini_api_key:
        logger.warning("GEMINI_API_KEY is missing")


@app.get("/health")
def health():
    qdrant_status = "unreachable"
    try:
        client = QdrantClient(url=settings.qdrant_url)
        client.get_collections()
        qdrant_status = "reachable"
    except Exception as e:
        logger.warning(f"Qdrant health check failed: {e}")

    gemini_status = "unreachable"
    try:
        gemini_client = genai.Client(api_key=settings.gemini_api_key)
        next(iter(gemini_client.models.list()), None)
        gemini_status = "reachable"
    except Exception as e:
        logger.warning(f"Gemini health check failed: {e}")

    overall = "ok" if qdrant_status == "reachable" and gemini_status == "reachable" else "degraded"
    body = {"status": overall, "qdrant": qdrant_status, "gemini": gemini_status}

    if overall != "ok":
        return JSONResponse(status_code=503, content=body)
    return body