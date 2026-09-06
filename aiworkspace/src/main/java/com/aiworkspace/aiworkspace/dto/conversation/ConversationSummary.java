package com.aiworkspace.aiworkspace.dto.conversation;

import java.time.LocalDateTime;
import java.util.UUID;

public record ConversationSummary(
        UUID id,
        String title,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}