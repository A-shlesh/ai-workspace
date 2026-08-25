import { useState, useEffect } from "react";
import type { FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import * as workspaceApi from "../api/workspace";
import type { Workspace } from "../api/workspace";

export default function WorkspaceListPage() {
  const { accessToken } = useAuth();
  const navigate = useNavigate();

  const [workspaces, setWorkspaces] = useState<Workspace[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [newName, setNewName] = useState("");
  const [isCreating, setIsCreating] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  const fetchWorkspaces = async () => {
    if (!accessToken) return;
    setIsLoading(true);
    setError(null);
    try {
      const data = await workspaceApi.listWorkspaces(accessToken);
      setWorkspaces(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load workspaces");
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchWorkspaces();
    
  }, [accessToken]);

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault();
    if (!accessToken || !newName.trim()) return;

    setIsCreating(true);
    setCreateError(null);
    try {
      await workspaceApi.createWorkspace(accessToken, newName.trim());
      setNewName("");
      await fetchWorkspaces();
    } catch (err) {
      setCreateError(err instanceof Error ? err.message : "Failed to create workspace");
    } finally {
      setIsCreating(false);
    }
  };

  return (
    <div className="max-w-2xl mx-auto p-6">
      <h1 className="text-2xl font-semibold mb-4">Workspaces</h1>

      <form onSubmit={handleCreate} className="flex gap-2 mb-6">
        <input
          type="text"
          value={newName}
          onChange={(e) => setNewName(e.target.value)}
          placeholder="New workspace name"
          className="flex-1 border rounded px-3 py-2"
        />
        <button
          type="submit"
          disabled={isCreating || !newName.trim()}
          className="bg-blue-600 text-white px-4 py-2 rounded disabled:opacity-50"
        >
          {isCreating ? "Creating..." : "Create Workspace"}
        </button>
      </form>
      {createError && <p className="text-red-600 text-sm mb-4">{createError}</p>}

      {isLoading && <p>Loading workspaces...</p>}
      {error && <p className="text-red-600">{error}</p>}

      {!isLoading && !error && workspaces.length === 0 && (
        <p className="text-gray-500">No workspaces yet. Create one above.</p>
      )}

      <ul className="space-y-2">
        {workspaces.map((ws) => (
          <li
            key={ws.id}
            onClick={() => navigate(`/workspaces/${ws.id}`)}
            className="flex items-center justify-between border border-neutral-700 rounded px-4 py-3 cursor-pointer hover:bg-neutral-900">
          
            <span>{ws.name}</span>
            <span className="text-xs px-2 py-1 rounded bg-neutral-700 text-neutral-200">
              {ws.role}
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}