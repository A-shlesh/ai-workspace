package com.aiworkspace.aiworkspace.dto;

import java.util.List;

public record AiQueryResponse(String answer, List<Source> sources) {

    public record Source(
            @com.fasterxml.jackson.annotation.JsonProperty("file_id") String fileId,
            @com.fasterxml.jackson.annotation.JsonProperty("chunk_index") int chunkIndex,
            String text
    ) {}
}