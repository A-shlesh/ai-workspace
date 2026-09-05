import { useState } from "react";
import * as conversationsApi from "../api/conversations";
import type { ConversationSearchResult } from "../api/conversations";
import { boldMarkdownToHtml } from "../utils/textFormat";

interface ConversationSearchBarProps {
  workspaceId: string;
  accessToken: string;
  onSelectResult: (conversationId: string) => void;
}

export default function ConversationSearchBar({ workspaceId, accessToken, onSelectResult }: ConversationSearchBarProps) {
  const [query, setQuery] = useState("");
  const [results, setResults] = useState<ConversationSearchResult[]>([]);
  const [isSearching, setIsSearching] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [hasSearched, setHasSearched] = useState(false);

  const handleSearch = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!query.trim()) return;
    setIsSearching(true);
    setError(null);
    try {
      setResults(await conversationsApi.searchConversations(accessToken, workspaceId, query.trim()));
      setHasSearched(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Search failed");
    } finally {
      setIsSearching(false);
    }
  };

  return (
    <div>
      <form onSubmit={handleSearch} className="flex gap-2">
        <input
          type="text"
          value={query}
          onChange={(e) => {
            const value = e.target.value;
            setQuery(value);
            if (!value.trim()) {
              setResults([]);
              setHasSearched(false);
              setError(null);
            }
          }}
          placeholder="Search conversations..."
          className="flex-1 border border-neutral-700 rounded px-3 py-2 bg-transparent text-white placeholder-neutral-500 text-sm"
        />
        <button
          type="submit"
          disabled={isSearching || !query.trim()}
          className="bg-neutral-800 text-white px-3 py-2 rounded text-sm disabled:opacity-50"
        >
          {isSearching ? "..." : "Search"}
        </button>
      </form>

      {error && <p className="text-red-600 text-sm mt-2">{error}</p>}

      {hasSearched && !error && (
        results.length === 0 ? (
          <p className="text-neutral-500 text-sm mt-2">No matches.</p>
        ) : (
          <ul className="mt-2 space-y-1">
            {results.map((r) => (
              <li key={r.messageId}>
                <button
                  onClick={() => onSelectResult(r.conversationId)}
                  className="w-full text-left px-3 py-2 rounded text-sm text-neutral-300 hover:bg-neutral-800"
                >
                  <span className="text-xs text-violet-400 uppercase">{r.role}</span>
                  <span
                    className="block truncate"
                    dangerouslySetInnerHTML={{ __html: boldMarkdownToHtml(r.snippet) }}
                  />
                  <span className="block text-xs text-neutral-500">
                    {r.conversationTitle || "Untitled"} · {new Date(r.createdAt).toLocaleDateString()}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        )
      )}
    </div>
  );
}