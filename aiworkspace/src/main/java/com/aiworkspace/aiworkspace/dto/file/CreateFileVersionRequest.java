package com.aiworkspace.aiworkspace.dto.file;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public record CreateFileVersionRequest(
        @JsonProperty("workspace_id") UUID workspaceId,
        @JsonProperty("parent_file_id") UUID parentFileId,
        @JsonProperty("storage_key") String storageKey,
        @JsonProperty("original_filename") String originalFilename,
        @JsonProperty("content_type") String contentType,
        @JsonProperty("size_bytes") Long sizeBytes
) {}