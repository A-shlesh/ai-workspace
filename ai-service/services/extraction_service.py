from fastapi import HTTPException
from minio import Minio
from minio.error import S3Error
from pypdf import PdfReader
import io

from config import settings

_minio_client = Minio(
    settings.minio_endpoint,
    access_key=settings.minio_access_key,
    secret_key=settings.minio_secret_key,
    secure=settings.minio_secure,
)

CHUNK_SIZE_WORDS = 500
CHUNK_OVERLAP_WORDS = 50


def _infer_extension(storage_key: str) -> str:
    return storage_key.rsplit(".", 1)[-1].lower() if "." in storage_key else ""


def _extract_text(data: bytes, storage_key: str, content_type: str | None) -> str:
    ext = _infer_extension(storage_key)
    is_pdf = content_type == "application/pdf" or ext == "pdf"
    is_text = content_type in ("text/plain", "text/markdown") or ext in ("txt", "md")

    if is_pdf:
        reader = PdfReader(io.BytesIO(data))
        return "\n".join(page.extract_text() or "" for page in reader.pages)
    if is_text:
        return data.decode("utf-8", errors="replace")

    raise HTTPException(
        status_code=415,
        detail=f"Unsupported file type for storage_key '{storage_key}' (content_type={content_type})",
    )


def _chunk_text(text: str) -> list[dict]:
    words = text.split()
    if not words:
        return []

    chunks = []
    step = CHUNK_SIZE_WORDS - CHUNK_OVERLAP_WORDS
    idx = 0
    chunk_index = 0
    while idx < len(words):
        window = words[idx : idx + CHUNK_SIZE_WORDS]
        chunks.append({"chunk_index": chunk_index, "text": " ".join(window)})
        chunk_index += 1
        idx += step
    return chunks


def download_object(storage_key: str) -> bytes:
    try:
        response = _minio_client.get_object(settings.minio_bucket, storage_key)
        data = response.read()
        response.close()
        response.release_conn()
        return data
    except S3Error as e:
        if e.code == "NoSuchKey":
            raise HTTPException(status_code=404, detail=f"File not found: {storage_key}")
        raise HTTPException(status_code=500, detail=f"MinIO error: {e.code}")


def extract_full_text(storage_key: str, content_type: str | None = None) -> str:
    """Full extracted text, no chunking — used by edit_tool for section splicing / full regen."""
    data = download_object(storage_key)
    return _extract_text(data, storage_key, content_type)


def upload_object(storage_key: str, data: bytes, content_type: str) -> None:
    """Writes a new object to the same bucket — used by edit_tool to save new file versions."""
    _minio_client.put_object(
        settings.minio_bucket, storage_key, io.BytesIO(data), length=len(data), content_type=content_type
    )


def extract_and_chunk(storage_key: str, content_type: str | None = None) -> list[dict]:
    data = download_object(storage_key)
    text = _extract_text(data, storage_key, content_type)
    return _chunk_text(text)