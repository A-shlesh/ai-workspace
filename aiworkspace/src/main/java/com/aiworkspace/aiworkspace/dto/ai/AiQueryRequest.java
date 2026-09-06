package com.aiworkspace.aiworkspace.dto.ai;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AiQueryRequest(
        String question,
        @JsonProperty("workspace_id") String workspaceId
) {}