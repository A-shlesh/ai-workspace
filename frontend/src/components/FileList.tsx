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

export default function FileList({ workspaceId, accessToken, canManageFiles, refreshKey }: FileListProps) {
  const [files, setFiles] = useState<FileMetadata[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [deletingId, setDeletingId] = useState<string | null>(null);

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

  return (
    <div className="mt-4">
      {error && <p className="text-red-600 text-sm mb-2">{error}</p>}
      {files.length === 0 ? (
        <p className="text-neutral-400">No files yet.</p>
      ) : (
        <ul className="divide-y divide-neutral-800 border border-neutral-800 rounded">
          {files.map((file) => (
            <li key={file.id} className="flex items-center justify-between px-4 py-3">
              <div>
                <p className="text-white">{file.originalFilename}</p>
                <p className="text-xs text-neutral-500">
                  {formatSize(file.sizeBytes)} · {new Date(file.createdAt).toLocaleDateString()}
                </p>
              </div>
              <div className="flex gap-3">
                <button
                  onClick={() => handleDownload(file.id)}
                  className="text-violet-400 hover:text-violet-300 text-sm"
                >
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
          ))}
        </ul>
      )}
    </div>
  );
}