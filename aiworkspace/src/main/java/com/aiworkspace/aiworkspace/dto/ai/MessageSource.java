package com.aiworkspace.aiworkspace.dto.ai;

import com.fasterxml.jackson.annotation.JsonProperty;

public record MessageSource(
        @JsonProperty("file_id") String fileId,
        @JsonProperty("chunk_index") int chunkIndex,
        String text
) {}