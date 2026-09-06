package com.aiworkspace.aiworkspace.dto.ai;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record MessageResponse(UUID id, String role, String content, String responseType,
                              List<MessageSource> sources, LocalDateTime createdAt) {}