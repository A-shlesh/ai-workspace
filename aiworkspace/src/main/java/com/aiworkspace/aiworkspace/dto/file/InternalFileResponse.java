package com.aiworkspace.aiworkspace.dto.file;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public record InternalFileResponse(
        @JsonProperty("file_id") UUID fileId,
        @JsonProperty("workspace_id") UUID workspaceId,
        @JsonProperty("storage_key") String storageKey,
        @JsonProperty("original_filename") String originalFilename,
        @JsonProperty("content_type") String contentType
) {}