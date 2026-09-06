package com.aiworkspace.aiworkspace.dto.conversation;

import com.aiworkspace.aiworkspace.dto.ai.MessageSource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ConversationMessageResponse(
        UUID id,
        String role,
        String content,
        String responseType,
        List<MessageSource> sources,
        LocalDateTime createdAt
) {}