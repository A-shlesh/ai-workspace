package com.aiworkspace.aiworkspace.dto.workspace;

import java.time.LocalDateTime;
import java.util.UUID;

public record WorkspaceMemberResponse(
        UUID userId,
        String role,
        LocalDateTime joinedAt
) {
}