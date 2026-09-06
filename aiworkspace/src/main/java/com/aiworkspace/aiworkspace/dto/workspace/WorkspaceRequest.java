package com.aiworkspace.aiworkspace.dto.workspace;

import jakarta.validation.constraints.NotBlank;

public record WorkspaceRequest(
        @NotBlank(message = "Workspace name is required")
        String name
) {}