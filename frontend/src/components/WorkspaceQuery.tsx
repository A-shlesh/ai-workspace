import { useState, useEffect, useCallback, useRef } from "react";
import { streamWorkspaceQuery, type StreamSource, type EditMetadata } from "../api/queryStream";
import * as filesApi from "../api/files";
import type { FileMetadata } from "../api/files";
import EditProposalCard from "./EditProposalCard";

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
  const [answer, setAnswer] = useState("");
  const [sources, setSources] = useState<StreamSource[]>([]);
  const [responseType, setResponseType] = useState<string | null>(null);
  const [editMetadata, setEditMetadata] = useState<EditMetadata | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [files, setFiles] = useState<FileMetadata[]>([]);
  const answerRef = useRef("");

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
    setAnswer("");
    setSources([]);
    setResponseType(null);
    setEditMetadata(null);
    answerRef.current = "";

    await streamWorkspaceQuery(accessToken, workspaceId, question, {
      onSources: (s) => setSources(s),
      onToken: (content) => {
        answerRef.current += content;
        setAnswer(answerRef.current);
      },
      onDone: (payload) => {
        setAnswer(payload.answer);
        setSources(payload.sources);
        setResponseType(payload.responseType);
        setEditMetadata(payload.editMetadata);
        setLoading(false);
      },
      onError: (message) => {
        setError(message);
        setLoading(false);
      },
    });

    setLoading(false);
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

      {(answer || sources.length > 0) && !error && (
        <div className="mt-4">
          <div className="text-white">{renderAnswer(answer)}</div>

          {responseType === "edit" && editMetadata && (
            <EditProposalCard workspaceId={workspaceId} accessToken={accessToken} metadata={editMetadata} />
          )}

          {responseType !== "edit" &&
            (sources.length === 0 && !loading ? (
              <p className="text-neutral-500 text-sm italic mt-2">No relevant context found.</p>
            ) : sources.length > 0 ? (
              <ul className="mt-3 space-y-1 border-t border-neutral-800 pt-2">
                {sources.map((s, i) => (
                  <li key={`${s.fileId}-${s.chunkIndex}-${i}`} className="text-xs text-neutral-500">
                    From: {fileName(s.fileId)} (chunk {s.chunkIndex})
                  </li>
                ))}
              </ul>
            ) : null)}
        </div>
      )}
    </div>
  );
}