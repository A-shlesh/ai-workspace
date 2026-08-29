const BASE_URL = import.meta.env.VITE_API_BASE_URL;

export interface QuerySource {
  fileId: string;
  chunkIndex: number;
  text: string;
}

export interface QueryResponse {
  answer: string;
  sources: QuerySource[];
}

async function parseErrorMessage(res: Response): Promise<string> {
  try {
    const data = await res.json();
    return data.message || data.error || "Something went wrong";
  } catch {
    return "Something went wrong";
  }
}

export async function queryWorkspace(
  accessToken: string,
  workspaceId: string,
  question: string
): Promise<QueryResponse> {
  const res = await fetch(`${BASE_URL}/workspaces/${workspaceId}/query`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ question }),
  });

  if (!res.ok) {
    if (res.status === 502 || res.status === 503) {
      throw new Error("AI service is unavailable. Please try again shortly.");
    }
    throw new Error(await parseErrorMessage(res));
  }

  const data = await res.json();
  return {
    answer: data.answer,
    sources: (data.sources ?? []).map((s: any) => ({
      fileId: s.file_id,
      chunkIndex: s.chunk_index,
      text: s.text,
    })),
  };
}