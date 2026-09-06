package com.aiworkspace.aiworkspace.dto.workspace;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record WorkspaceQueryRequest(
        @NotBlank(message = "Question is required")
        String question,
        UUID conversationId
) {}