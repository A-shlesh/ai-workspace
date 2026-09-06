package com.aiworkspace.aiworkspace.dto.file;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public record CreateFileVersionResponse(
        @JsonProperty("id") UUID id,
        @JsonProperty("storage_key") String storageKey,
        @JsonProperty("index_status") String indexStatus
) {}