import { useState, useEffect } from "react";
import { useParams, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import * as workspaceApi from "../api/workspace";
import type { Workspace } from "../api/workspace";
import FileUpload from "../components/FileUpload";
import FileList from "../components/FileList";
import WorkspaceQuery from "../components/WorkspaceQuery";
import ConversationSidebar from "../components/ConversationSidebar";
import ConversationSearchBar from "../components/ConversationSearchBar";
import ConversationHistoryPanel from "../components/ConversationHistoryPanel";

export default function WorkspaceDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { accessToken } = useAuth();
  const navigate = useNavigate();

  const [workspace, setWorkspace] = useState<Workspace | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [isEditing, setIsEditing] = useState(false);
  const [editName, setEditName] = useState("");
  const [isSaving, setIsSaving] = useState(false);
  const [renameError, setRenameError] = useState<string | null>(null);

  const [showConfirmDelete, setShowConfirmDelete] = useState(false);
  const [isDeleting, setIsDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState<string | null>(null);

  const [fileRefreshKey, setFileRefreshKey] = useState(0);
  const [conversationRefreshKey, setConversationRefreshKey] = useState(0);
  const [selectedConversationId, setSelectedConversationId] = useState<string | null>(null);

  const fetchWorkspace = async () => {
    if (!accessToken || !id) return;
    setIsLoading(true);
    setError(null);
    try {
      const data = await workspaceApi.getWorkspace(accessToken, id);
      setWorkspace(data);
      setEditName(data.name);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load workspace");
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchWorkspace();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [accessToken, id]);

  const handleRename = async () => {
    if (!accessToken || !id || !editName.trim()) return;
    setIsSaving(true);
    setRenameError(null);
    try {
      const updated = await workspaceApi.renameWorkspace(accessToken, id, editName.trim());
      setWorkspace(updated);
      setIsEditing(false);
    } catch (err) {
      setRenameError(err instanceof Error ? err.message : "Failed to rename workspace");
    } finally {
      setIsSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!accessToken || !id) return;
    setIsDeleting(true);
    setDeleteError(null);
    try {
      await workspaceApi.deleteWorkspace(accessToken, id);
      navigate("/workspaces");
    } catch (err) {
      setDeleteError(err instanceof Error ? err.message : "Failed to delete workspace");
      setIsDeleting(false);
    }
  };

  const handleSelectConversation = (convId: string) => {
    setSelectedConversationId((prev) => (prev === convId ? null : convId));
  };

  if (isLoading) return <div className="max-w-2xl mx-auto p-6">Loading workspace...</div>;

  if (error) {
    return (
      <div className="max-w-2xl mx-auto p-6">
        <p className="text-red-600 mb-4">{error}</p>
        <button onClick={() => navigate("/workspaces")} className="text-blue-600 underline">
          Back to Workspaces
        </button>
      </div>
    );
  }

  if (!workspace) return null;

  const isOwner = workspace.role === "OWNER";
  const canManageFiles = workspace.role === "OWNER" || workspace.role === "EDITOR";

  return (
    <div className="max-w-2xl mx-auto p-6">
      <button onClick={() => navigate("/workspaces")} className="text-blue-600 underline mb-4 block">
        ← Back to Workspaces
      </button>

      <div className="border rounded p-6">
        <div className="flex items-center justify-between mb-4">
          {isEditing ? (
            <div className="flex-1 flex gap-2">
              <input
                type="text"
                value={editName}
                onChange={(e) => setEditName(e.target.value)}
                className="flex-1 border rounded px-3 py-2"
              />
              <button
                onClick={handleRename}
                disabled={isSaving || !editName.trim()}
                className="bg-blue-600 text-white px-4 py-2 rounded disabled:opacity-50"
              >
                {isSaving ? "Saving..." : "Save"}
              </button>
              <button
                onClick={() => {
                  setIsEditing(false);
                  setEditName(workspace.name);
                  setRenameError(null);
                }}
                className="border px-4 py-2 rounded"
              >
                Cancel
              </button>
            </div>
          ) : (
            <>
              <h1 className="text-2xl font-semibold">{workspace.name}</h1>
             <span className="text-xs px-2 py-1 rounded bg-neutral-700 text-neutral-200">
              </span>
            </>
          )}
        </div>
        {renameError && <p className="text-red-600 text-sm mb-4">{renameError}</p>}

        {isOwner && !isEditing && (
          <div className="flex gap-2 mt-4">
            <button onClick={() => setIsEditing(true)} className="border px-4 py-2 rounded">
              Rename
            </button>
            <button
              onClick={() => setShowConfirmDelete(true)}
              className="border border-red-600 text-red-600 px-4 py-2 rounded"
            >
              Delete
            </button>
          </div>
        )}

        {showConfirmDelete && (
          <div className="mt-4 border border-red-700 bg-red-950 rounded p-4">
  <p className="mb-3 text-white">Delete "{workspace.name}"? This cannot be undone.</p>
            {deleteError && <p className="text-red-600 text-sm mb-2">{deleteError}</p>}
            <div className="flex gap-2">
              <button
                onClick={handleDelete}
                disabled={isDeleting}
                className="bg-red-600 text-white px-4 py-2 rounded disabled:opacity-50"
              >
                {isDeleting ? "Deleting..." : "Yes, delete"}
              </button>
              <button onClick={() => setShowConfirmDelete(false)} className="border px-4 py-2 rounded">
                Cancel
              </button>
            </div>
          </div>
        )}

         <div className="mt-6 border-t border-neutral-800 pt-6">
          <h2 className="text-lg font-semibold mb-2">Files</h2>
          {canManageFiles && (
            <FileUpload
              workspaceId={id!}
              accessToken={accessToken!}
              onUploadSuccess={() => setFileRefreshKey((k) => k + 1)}
            />
          )}
          <FileList
            workspaceId={id!}
            accessToken={accessToken!}
            canManageFiles={canManageFiles}
            refreshKey={fileRefreshKey}
          />
        </div>

        <WorkspaceQuery workspaceId={id!} accessToken={accessToken!} refreshKey={fileRefreshKey} />

        <div className="mt-6 border-t border-neutral-800 pt-6">
          <h2 className="text-lg font-semibold mb-2">Conversation history</h2>
          <ConversationSearchBar
            workspaceId={id!}
            accessToken={accessToken!}
            onSelectResult={handleSelectConversation}
          />
          <div className="mt-4">
            <ConversationSidebar
              workspaceId={id!}
              accessToken={accessToken!}
              selectedConversationId={selectedConversationId}
              onSelect={handleSelectConversation}
              refreshKey={conversationRefreshKey}
            />
          </div>
          {selectedConversationId && (
            <ConversationHistoryPanel conversationId={selectedConversationId} accessToken={accessToken!} />
          )}
        </div>
      </div>
    </div>
  );
}