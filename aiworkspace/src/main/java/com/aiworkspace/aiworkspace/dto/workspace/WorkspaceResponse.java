package com.aiworkspace.aiworkspace.dto.workspace;

import java.time.LocalDateTime;
import java.util.UUID;

public record WorkspaceResponse(
        UUID id,
        String name,
        UUID ownerId,
        String role,
        LocalDateTime createdAt
) {}