const BASE_URL = import.meta.env.VITE_API_BASE_URL;

export interface Workspace {
  id: string;
  name: string;
  ownerId: string;
  role: string;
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
    "Content-Type": "application/json",
    Authorization: `Bearer ${accessToken}`,
  };
}

export async function createWorkspace(accessToken: string, name: string): Promise<Workspace> {
  const res = await fetch(`${BASE_URL}/workspaces`, {
    method: "POST",
    headers: authHeaders(accessToken),
    body: JSON.stringify({ name }),
  });
  if (!res.ok) throw new Error(await parseErrorMessage(res));
  return res.json();
}

export async function listWorkspaces(accessToken: string): Promise<Workspace[]> {
  const res = await fetch(`${BASE_URL}/workspaces`, {
    method: "GET",
    headers: authHeaders(accessToken),
  });
  if (!res.ok) throw new Error(await parseErrorMessage(res));
  return res.json();
}

export async function getWorkspace(accessToken: string, id: string): Promise<Workspace> {
  const res = await fetch(`${BASE_URL}/workspaces/${id}`, {
    method: "GET",
    headers: authHeaders(accessToken),
  });
  if (!res.ok) throw new Error(await parseErrorMessage(res));
  return res.json();
}

export async function renameWorkspace(accessToken: string, id: string, name: string): Promise<Workspace> {
  const res = await fetch(`${BASE_URL}/workspaces/${id}`, {
    method: "PUT",
    headers: authHeaders(accessToken),
    body: JSON.stringify({ name }),
  });
  if (!res.ok) throw new Error(await parseErrorMessage(res));
  return res.json();
}

export async function deleteWorkspace(accessToken: string, id: string): Promise<void> {
  const res = await fetch(`${BASE_URL}/workspaces/${id}`, {
    method: "DELETE",
    headers: authHeaders(accessToken),
  });
  if (!res.ok) throw new Error(await parseErrorMessage(res));
}