package com.aiworkspace.aiworkspace.dto.file;

import com.fasterxml.jackson.annotation.JsonProperty;

public record IngestRequest(
        @JsonProperty("storage_key") String storageKey,
        @JsonProperty("file_id") String fileId,
        @JsonProperty("workspace_id") String workspaceId
) {}