package com.aiworkspace.aiworkspace.dto.workspace;

import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AddMemberRequest(
        @NotNull UUID userId,
        @NotNull WorkspaceRole role
) {}