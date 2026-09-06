package com.aiworkspace.aiworkspace.dto.conversation;

import java.time.LocalDateTime;
import java.util.UUID;

public record ConversationSearchResult(
        UUID conversationId,
        String conversationTitle,
        UUID messageId,
        String role,
        String snippet,
        LocalDateTime createdAt,
        double rank
) {}