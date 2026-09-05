const BASE_URL = import.meta.env.VITE_API_BASE_URL;

export interface ConversationSummary {
  id: string;
  title: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface MessageSourceDto {
  fileId: string;
  chunkIndex: number;
  text: string;
}

export interface ConversationMessage {
  id: string;
  role: string;
  content: string;
  responseType: string | null;
  sources: MessageSourceDto[] | null;
  createdAt: string;
}

export interface ConversationSearchResult {
  conversationId: string;
  conversationTitle: string | null;
  messageId: string;
  role: string;
  snippet: string;
  createdAt: string;
  rank: number;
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
  return { Authorization: `Bearer ${accessToken}` };
}

export async function listConversations(accessToken: string, workspaceId: string): Promise<ConversationSummary[]> {
  const res = await fetch(`${BASE_URL}/workspaces/${workspaceId}/conversations`, {
    method: "GET",
    headers: authHeaders(accessToken),
  });
  if (!res.ok) throw new Error(await parseErrorMessage(res));
  return res.json();
}

export async function getMessages(accessToken: string, conversationId: string): Promise<ConversationMessage[]> {
  const res = await fetch(`${BASE_URL}/conversations/${conversationId}/messages`, {
    method: "GET",
    headers: authHeaders(accessToken),
  });
  if (!res.ok) throw new Error(await parseErrorMessage(res));
  return res.json();
}

export async function searchConversations(
  accessToken: string,
  workspaceId: string,
  q: string
): Promise<ConversationSearchResult[]> {
  const res = await fetch(
    `${BASE_URL}/workspaces/${workspaceId}/conversations/search?q=${encodeURIComponent(q)}`,
    { method: "GET", headers: authHeaders(accessToken) }
  );
  if (!res.ok) throw new Error(await parseErrorMessage(res));
  return res.json();
}

export async function summarizeConversation(accessToken: string, conversationId: string): Promise<string> {
  const res = await fetch(`${BASE_URL}/conversations/${conversationId}/summarize`, {
    method: "POST",
    headers: authHeaders(accessToken),
  });
  if (!res.ok) throw new Error(await parseErrorMessage(res));
  const data = await res.json();
  return data.summary;
}

export async function deleteConversation(accessToken: string, conversationId: string): Promise<void> {
  const res = await fetch(`${BASE_URL}/conversations/${conversationId}`, {
    method: "DELETE",
    headers: authHeaders(accessToken),
  });
  if (!res.ok) throw new Error(await parseErrorMessage(res));
}