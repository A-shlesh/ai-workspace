const BASE_URL = import.meta.env.VITE_API_BASE_URL;

export interface FileMetadata {
  id: string;
  originalFilename: string;
  contentType: string;
  sizeBytes: number;
  indexStatus: "PENDING" | "INDEXED" | "FAILED";
  parentFileId: string | null;
  rootFileId: string;
  createdAt: string;
}

async function parseErrorMessage(res: Response): Promise<string> {
  try {
    const data = await res.json();
    return data.message || data.error || "Something went wrong";
  } catch {
    return "Something went wrong";
  }
}

function authHeaders(accessToken: string) {
  return {
    Authorization: `Bearer ${accessToken}`,
  };
}

export async function uploadFile(
  accessToken: string,
  workspaceId: string,
  file: File
): Promise<FileMetadata> {
  const formData = new FormData();
  formData.append("file", file);

  const res = await fetch(`${BASE_URL}/workspaces/${workspaceId}/files`, {
    method: "POST",
    headers: authHeaders(accessToken),
    body: formData,
  });

  if (!res.ok) throw new Error(await parseErrorMessage(res));
  return res.json();
}

export async function listFiles(accessToken: string, workspaceId: string): Promise<FileMetadata[]> {
  const res = await fetch(`${BASE_URL}/workspaces/${workspaceId}/files`, {
    method: "GET",
    headers: authHeaders(accessToken),
  });

  if (!res.ok) throw new Error(await parseErrorMessage(res));
  return res.json();
}

export async function getDownloadUrl(
  accessToken: string,
  workspaceId: string,
  fileId: string
): Promise<string> {
  const res = await fetch(`${BASE_URL}/workspaces/${workspaceId}/files/${fileId}/download`, {
    method: "GET",
    headers: authHeaders(accessToken),
  });

  if (!res.ok) throw new Error(await parseErrorMessage(res));
  const data = await res.json();
  return data.url;
}

export async function deleteFile(accessToken: string, workspaceId: string, fileId: string): Promise<void> {
  const res = await fetch(`${BASE_URL}/workspaces/${workspaceId}/files/${fileId}`, {
    method: "DELETE",
    headers: authHeaders(accessToken),
  });

  if (!res.ok) throw new Error(await parseErrorMessage(res));
}