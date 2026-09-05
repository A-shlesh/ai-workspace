import { useState, useEffect, useCallback } from "react";
import * as filesApi from "../api/files";
import type { FileMetadata } from "../api/files";

interface FileListProps {
  workspaceId: string;
  accessToken: string;
  canManageFiles: boolean;
  refreshKey: number;
}

function formatSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

const statusStyles: Record<string, string> = {
  PENDING: "bg-yellow-900 text-yellow-300",
  INDEXED: "bg-green-900 text-green-300",
  FAILED: "bg-red-900 text-red-300",
};

const statusLabels: Record<string, string> = {
  PENDING: "Indexing...",
  INDEXED: "Ready",
  FAILED: "Failed",
};

function groupByRoot(files: FileMetadata[]): FileMetadata[][] {
  const groups = new Map<string, FileMetadata[]>();
  for (const f of files) {
    const key = f.rootFileId;
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key)!.push(f);
  }
  return Array.from(groups.values()).map((g) =>
    [...g].sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
  );
}

export default function FileList({ workspaceId, accessToken, canManageFiles, refreshKey }: FileListProps) {
  const [files, setFiles] = useState<FileMetadata[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [expandedRoots, setExpandedRoots] = useState<Set<string>>(new Set());

  const fetchFiles = useCallback(async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await filesApi.listFiles(accessToken, workspaceId);
      setFiles(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load files");
    } finally {
      setIsLoading(false);
    }
  }, [accessToken, workspaceId]);

  useEffect(() => {
    fetchFiles();
  }, [fetchFiles, refreshKey]);

  const toggleExpanded = (rootId: string) => {
    setExpandedRoots((prev) => {
      const next = new Set(prev);
      if (next.has(rootId)) next.delete(rootId);
      else next.add(rootId);
      return next;
    });
  };

  const handleDownload = async (fileId: string) => {
    try {
      const url = await filesApi.getDownloadUrl(accessToken, workspaceId, fileId);
      window.open(url, "_blank");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to download file");
    }
  };

  const handleDelete = async (fileId: string) => {
    setDeletingId(fileId);
    setError(null);
    try {
      await filesApi.deleteFile(accessToken, workspaceId, fileId);
      await fetchFiles();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to delete file");
    } finally {
      setDeletingId(null);
    }
  };

  if (isLoading) return <p className="text-neutral-400 mt-4">Loading files...</p>;

  const groups = groupByRoot(files);

  const renderFileRow = (file: FileMetadata) => (
    <li key={file.id} className="flex items-center justify-between px-4 py-3">
      <div>
        <div className="flex items-center gap-2">
          <p className="text-white">{file.originalFilename}</p>
          <span className={`text-xs px-2 py-0.5 rounded ${statusStyles[file.indexStatus] ?? "bg-neutral-800 text-neutral-400"}`}>
            {statusLabels[file.indexStatus] ?? file.indexStatus}
          </span>
        </div>
        <p className="text-xs text-neutral-500">
          {formatSize(file.sizeBytes)} · {new Date(file.createdAt).toLocaleDateString()}
        </p>
      </div>
      <div className="flex gap-3">
        <button onClick={() => handleDownload(file.id)} className="text-violet-400 hover:text-violet-300 text-sm">
          Download
        </button>
        {canManageFiles && (
          <button
            onClick={() => handleDelete(file.id)}
            disabled={deletingId === file.id}
            className="text-red-600 hover:text-red-500 text-sm disabled:opacity-50"
          >
            {deletingId === file.id ? "Deleting..." : "Delete"}
          </button>
        )}
      </div>
    </li>
  );

  return (
    <div className="mt-4">
      {error && <p className="text-red-600 text-sm mb-2">{error}</p>}
      {groups.length === 0 ? (
        <p className="text-neutral-400">No files yet.</p>
      ) : (
        <div className="space-y-3">
          {groups.map((group) => {
            const [latest, ...older] = group;
            const isExpanded = expandedRoots.has(latest.rootFileId);
            return (
              <div key={latest.rootFileId} className="border border-neutral-800 rounded">
                <ul className="divide-y divide-neutral-800">{renderFileRow(latest)}</ul>
                {older.length > 0 && (
                  <>
                    <button
                      onClick={() => toggleExpanded(latest.rootFileId)}
                      className="w-full text-left text-xs text-neutral-500 px-4 py-2 border-t border-neutral-800 hover:text-neutral-300"
                    >
                      {isExpanded ? "Hide" : "Show"} {older.length} earlier version{older.length > 1 ? "s" : ""}
                    </button>
                    {isExpanded && (
                      <ul className="divide-y divide-neutral-900 border-t border-neutral-800">
                        {older.map(renderFileRow)}
                      </ul>
                    )}
                  </>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}