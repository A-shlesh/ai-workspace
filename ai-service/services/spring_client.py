import httpx

from config import settings

TIMEOUT = 10.0


def get_file(file_id: str, workspace_id: str) -> dict | None:
    """Returns file metadata dict, or None if not found / not in this workspace."""
    try:
        resp = httpx.get(
            f"{settings.spring_boot_base_url}/internal/files/{file_id}",
            params={"workspaceId": workspace_id},
            timeout=TIMEOUT,
        )
    except httpx.RequestError as e:
        raise RuntimeError(f"Spring Boot file lookup failed: {e}") from e

    if resp.status_code == 404:
        return None
    if resp.status_code != 200:
        raise RuntimeError(f"Spring Boot file lookup returned {resp.status_code}")
    return resp.json()


def create_file_version(
    workspace_id: str,
    parent_file_id: str,
    storage_key: str,
    original_filename: str,
    content_type: str,
    size_bytes: int,
) -> dict:
    """Creates the new-version FileMetadata row and triggers ingestion (Spring Boot side)."""
    try:
        resp = httpx.post(
            f"{settings.spring_boot_base_url}/internal/files",
            json={
                "workspace_id": workspace_id,
                "parent_file_id": parent_file_id,
                "storage_key": storage_key,
                "original_filename": original_filename,
                "content_type": content_type,
                "size_bytes": size_bytes,
            },
            timeout=TIMEOUT,
        )
    except httpx.RequestError as e:
        raise RuntimeError(f"Spring Boot file version creation failed: {e}") from e

    if resp.status_code not in (200, 201):
        raise RuntimeError(f"Spring Boot file version creation returned {resp.status_code}")
    return resp.json()