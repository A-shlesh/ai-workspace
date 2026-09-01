package com.aiworkspace.aiworkspace.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ConversationSummaryResponse(UUID id, String title, LocalDateTime createdAt, LocalDateTime updatedAt) {}