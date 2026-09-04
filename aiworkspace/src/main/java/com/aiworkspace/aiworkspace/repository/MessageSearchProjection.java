package com.aiworkspace.aiworkspace.repository;

import java.time.LocalDateTime;
import java.util.UUID;

public interface MessageSearchProjection {
    UUID getMessageId();
    UUID getConversationId();
    String getConversationTitle();
    String getRole();
    LocalDateTime getCreatedAt();
    Double getRank();
    String getSnippet();
}