package com.aiworkspace.aiworkspace.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AiQueryRequest(
        String question,
        @JsonProperty("workspace_id") String workspaceId
) {}