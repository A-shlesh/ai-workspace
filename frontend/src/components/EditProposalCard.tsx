import { useState } from "react";
import * as filesApi from "../api/files";
import type { EditMetadata } from "../api/queryStream";

interface EditProposalCardProps {
  workspaceId: string;
  accessToken: string;
  metadata: EditMetadata;
}

export default function EditProposalCard({ workspaceId, accessToken, metadata }: EditProposalCardProps) {
  const [acknowledged, setAcknowledged] = useState(false);
  const [viewError, setViewError] = useState<string | null>(null);

  const handleView = async () => {
    try {
      const url = await filesApi.getDownloadUrl(accessToken, workspaceId, metadata.newFileId);
      window.open(url, "_blank");
    } catch (err) {
      setViewError(err instanceof Error ? err.message : "Couldn't open file");
    }
  };

  return (
    <div
      className={`mt-3 border rounded p-4 ${
        acknowledged ? "border-neutral-700 bg-neutral-900 opacity-70" : "border-violet-700 bg-violet-950"
      }`}
    >
      <p className="text-sm text-violet-300 font-semibold mb-1">Proposed edit</p>
      <p className="text-white text-sm mb-3">{metadata.changeSummary}</p>
      {viewError && <p className="text-red-500 text-xs mb-2">{viewError}</p>}
      <div className="flex gap-2">
        <button
          onClick={handleView}
          className="text-xs border border-violet-500 text-violet-300 px-3 py-1.5 rounded"
        >
          View new version
        </button>
        <button
          onClick={() => setAcknowledged(true)}
          disabled={acknowledged}
          className="text-xs bg-violet-600 text-white px-3 py-1.5 rounded disabled:opacity-50"
        >
          {acknowledged ? "Acknowledged" : "Accept"}
        </button>
      </div>
    </div>
  );
}