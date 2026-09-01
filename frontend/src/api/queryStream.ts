const BASE_URL = import.meta.env.VITE_API_BASE_URL;

export interface StreamSource {
  fileId: string;
  chunkIndex: number;
  text: string;
}

export interface EditMetadata {
  newFileId: string;
  originalFileId: string;
  scope: "section" | "full";
  changeSummary: string;
}

export interface StreamCallbacks {
  onSources?: (sources: StreamSource[]) => void;
  onToken?: (content: string) => void;
  onDone?: (payload: {
    responseType: string;
    answer: string;
    sources: StreamSource[];
    editMetadata: EditMetadata | null;
  }) => void;
  onError?: (message: string) => void;
}

function mapSources(raw: any[]): StreamSource[] {
  return (raw ?? []).map((s) => ({
    fileId: s.file_id,
    chunkIndex: s.chunk_index,
    text: s.text,
  }));
}

function mapEditMetadata(raw: any | null): EditMetadata | null {
  if (!raw) return null;
  return {
    newFileId: raw.new_file_id,
    originalFileId: raw.original_file_id,
    scope: raw.scope,
    changeSummary: raw.change_summary,
  };
}

export async function streamWorkspaceQuery(
  accessToken: string,
  workspaceId: string,
  question: string,
  callbacks: StreamCallbacks
): Promise<void> {
  const res = await fetch(`${BASE_URL}/workspaces/${workspaceId}/query/stream`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ question }),
  });

  if (!res.ok || !res.body) {
    callbacks.onError?.(
      res.status === 403 || res.status === 404
        ? "You don't have access to this workspace."
        : "AI service is unavailable. Please try again shortly."
    );
    return;
  }

  const reader = res.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });

    const parts = buffer.split("\n\n");
    buffer = parts.pop() ?? "";

    for (const part of parts) {
      const line = part.trim();
      if (!line.startsWith("data:")) continue;
      const jsonStr = line.slice(5).trim();
      if (!jsonStr) continue;

      let event: any;
      try {
        event = JSON.parse(jsonStr);
      } catch {
        continue;
      }

      switch (event.type) {
        case "sources":
          callbacks.onSources?.(mapSources(event.sources));
          break;
        case "token":
          callbacks.onToken?.(event.content);
          break;
        case "done":
          callbacks.onDone?.({
            responseType: event.response_type,
            answer: event.answer,
            sources: mapSources(event.sources),
            editMetadata: mapEditMetadata(event.edit_metadata),
          });
          break;
        case "error":
          callbacks.onError?.(event.message || "Something went wrong");
          break;
      }
    }
  }
}