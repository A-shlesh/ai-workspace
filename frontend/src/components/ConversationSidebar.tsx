import { useState, useEffect, useCallback } from "react";
import * as conversationsApi from "../api/conversations";
import type { ConversationSummary } from "../api/conversations";

interface ConversationSidebarProps {
  workspaceId: string;
  accessToken: string;
  selectedConversationId: string | null;
  onSelect: (conversationId: string) => void;
  refreshKey: number;
}

export default function ConversationSidebar({
  workspaceId,
  accessToken,
  selectedConversationId,
  onSelect,
  refreshKey,
}: ConversationSidebarProps) {
  const [conversations, setConversations] = useState<ConversationSummary[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [confirmingId, setConfirmingId] = useState<string | null>(null);

  const fetchConversations = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      setConversations(await conversationsApi.listConversations(accessToken, workspaceId));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load conversations");
    } finally {
      setIsLoading(false);
    }
  }, [accessToken, workspaceId]);

  useEffect(() => {
    fetchConversations();
  }, [fetchConversations, refreshKey]);

  const handleDelete = async (conversationId: string) => {
    setDeletingId(conversationId);
    setError(null);
    try {
      await conversationsApi.deleteConversation(accessToken, conversationId);
      if (selectedConversationId === conversationId) {
        onSelect(conversationId);
      }
      await fetchConversations();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to delete conversation");
    } finally {
      setDeletingId(null);
      setConfirmingId(null);
    }
  };

  if (isLoading) return <p className="text-neutral-400 text-sm">Loading conversations...</p>;

  return (
    <div>
      {error && <p className="text-red-600 text-sm mb-2">{error}</p>}
      {conversations.length === 0 ? (
        <p className="text-neutral-500 text-sm">No conversations yet.</p>
      ) : (
        <ul className="space-y-1">
          {conversations.map((c) => (
            <li key={c.id}>
              <div className="flex items-center gap-2">
                <button
                  onClick={() => onSelect(c.id)}
                  className={`flex-1 text-left px-3 py-2 rounded text-sm ${
                    selectedConversationId === c.id
                      ? "bg-violet-900 text-white"
                      : "text-neutral-300 hover:bg-neutral-800"
                  }`}
                >
                  {c.title || "Untitled conversation"}
                  <span className="block text-xs text-neutral-500">
                    {new Date(c.updatedAt).toLocaleString()}
                  </span>
                </button>

                {confirmingId !== c.id && (
                  <button
                    onClick={() => setConfirmingId(c.id)}
                    className="text-xs text-red-500 hover:text-red-400 border border-red-800 px-2 py-1 rounded shrink-0"
                  >
                    Delete
                  </button>
                )}
              </div>

              {confirmingId === c.id && (
                <div className="mt-1 border border-red-700 bg-red-950 rounded p-2 flex items-center justify-between">
                  <span className="text-xs text-red-300">Delete this conversation?</span>
                  <div className="flex gap-2">
                    <button
                      onClick={() => handleDelete(c.id)}
                      disabled={deletingId === c.id}
                      className="text-xs bg-red-600 text-white px-2 py-1 rounded disabled:opacity-50"
                    >
                      {deletingId === c.id ? "Deleting..." : "Delete"}
                    </button>
                    <button
                      onClick={() => setConfirmingId(null)}
                      className="text-xs border border-neutral-700 text-neutral-300 px-2 py-1 rounded"
                    >
                      Cancel
                    </button>
                  </div>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}