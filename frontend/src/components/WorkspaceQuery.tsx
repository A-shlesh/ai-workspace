import { useState, useEffect, useCallback } from "react";
import { queryWorkspace, type QueryResponse } from "../api/query";
import * as filesApi from "../api/files";
import type { FileMetadata } from "../api/files";

interface WorkspaceQueryProps {
  workspaceId: string;
  accessToken: string;
  refreshKey: number;
}

function renderInlineBold(text: string) {
  const parts = text.split(/(\*\*[^*]+\*\*)/g);
  return parts.map((part, i) =>
    part.startsWith("**") && part.endsWith("**") ? (
      <strong key={i}>{part.slice(2, -2)}</strong>
    ) : (
      <span key={i}>{part}</span>
    )
  );
}

function renderAnswer(text: string) {
  const lines = text.split("\n").filter((line) => line.trim() !== "");
  return lines.map((line, i) => (
    <p key={i} className={i > 0 ? "mt-2" : ""}>
      {renderInlineBold(line)}
    </p>
  ));
}

export default function WorkspaceQuery({ workspaceId, accessToken, refreshKey }: WorkspaceQueryProps) {
  const [question, setQuestion] = useState("");
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<QueryResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [files, setFiles] = useState<FileMetadata[]>([]);

  const fetchFiles = useCallback(async () => {
    try {
      const data = await filesApi.listFiles(accessToken, workspaceId);
      setFiles(data);
    } catch {
    }
  }, [accessToken, workspaceId]);

  useEffect(() => {
    fetchFiles();
  }, [fetchFiles, refreshKey]);

  const fileName = (fileId: string) =>
    files.find((f) => f.id === fileId)?.originalFilename ?? fileId;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!question.trim() || loading) return;
    setLoading(true);
    setError(null);
    setResult(null);
    try {
      const res = await queryWorkspace(accessToken, workspaceId, question);
      setResult(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Something went wrong");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="mt-6 border-t border-neutral-800 pt-6">
      <h2 className="text-lg font-semibold mb-2">Ask a question</h2>
      <form onSubmit={handleSubmit} className="flex gap-2">
        <input
          type="text"
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          disabled={loading}
          placeholder="Ask something about this workspace's files..."
          className="flex-1 border border-neutral-700 rounded px-3 py-2 bg-transparent text-white placeholder-neutral-500 disabled:opacity-50"
        />
        <button
          type="submit"
          disabled={loading || !question.trim()}
          className="bg-violet-600 text-white px-4 py-2 rounded disabled:opacity-50"
        >
          {loading ? "Thinking..." : "Ask"}
        </button>
      </form>

      {error && <p className="text-red-600 text-sm mt-3">{error}</p>}

      {result && (
        <div className="mt-4">
          <div className="text-white">{renderAnswer(result.answer)}</div>

          {result.sources.length === 0 ? (
            <p className="text-neutral-500 text-sm italic mt-2">No relevant context found.</p>
          ) : (
            <ul className="mt-3 space-y-1 border-t border-neutral-800 pt-2">
              {result.sources.map((s, i) => (
                <li key={`${s.fileId}-${s.chunkIndex}-${i}`} className="text-xs text-neutral-500">
                  From: {fileName(s.fileId)} (chunk {s.chunkIndex})
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}