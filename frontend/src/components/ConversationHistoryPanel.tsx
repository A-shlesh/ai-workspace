import { useState, useEffect, useCallback } from "react";
import * as conversationsApi from "../api/conversations";
import type { ConversationMessage } from "../api/conversations";
import { renderAnswer } from "../utils/textFormat";

interface ConversationHistoryPanelProps {
  conversationId: string;
  accessToken: string;
}

export default function ConversationHistoryPanel({ conversationId, accessToken }: ConversationHistoryPanelProps) {
  const [messages, setMessages] = useState<ConversationMessage[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [summary, setSummary] = useState<string | null>(null);
  const [isSummarizing, setIsSummarizing] = useState(false);
  const [summarizeError, setSummarizeError] = useState<string | null>(null);

  const fetchMessages = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    setSummary(null);
    try {
      setMessages(await conversationsApi.getMessages(accessToken, conversationId));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load conversation");
    } finally {
      setIsLoading(false);
    }
  }, [accessToken, conversationId]);

  useEffect(() => {
    fetchMessages();
  }, [fetchMessages]);

  const handleSummarize = async () => {
    setIsSummarizing(true);
    setSummarizeError(null);
    try {
      setSummary(await conversationsApi.summarizeConversation(accessToken, conversationId));
    } catch (err) {
      setSummarizeError(err instanceof Error ? err.message : "Failed to summarize");
    } finally {
      setIsSummarizing(false);
    }
  };

  if (isLoading) return <p className="text-neutral-400 text-sm">Loading conversation...</p>;

  return (
    <div className="border-t border-neutral-800 pt-4 mt-4">
      <div className="flex items-center justify-between mb-3">
        <h3 className="text-sm font-semibold text-neutral-300">Conversation history</h3>
        <button
          onClick={handleSummarize}
          disabled={isSummarizing || messages.length === 0}
          className="text-xs border border-violet-600 text-violet-300 px-3 py-1.5 rounded disabled:opacity-50"
        >
          {isSummarizing ? "Summarizing..." : "Summarize"}
        </button>
      </div>

      {error && <p className="text-red-600 text-sm mb-2">{error}</p>}
      {summarizeError && <p className="text-red-600 text-sm mb-2">{summarizeError}</p>}

      {summary && (
        <div className="mb-3 border border-violet-800 bg-violet-950 rounded p-3">
          <p className="text-xs text-violet-300 font-semibold mb-1">Summary</p>
          <div className="text-white text-sm">{renderAnswer(summary)}</div>
        </div>
      )}

      {messages.length === 0 ? (
        <p className="text-neutral-500 text-sm">No messages in this conversation.</p>
      ) : (
        <ul className="space-y-3">
          {messages.map((m) => (
            <li key={m.id} className="text-sm">
              <span className={`text-xs uppercase ${m.role === "user" ? "text-neutral-400" : "text-violet-400"}`}>
                {m.role}
              </span>
              <div className="text-white">{renderAnswer(m.content)}</div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}