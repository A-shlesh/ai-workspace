package com.aiworkspace.aiworkspace.dto;

import java.util.UUID;

public record WorkspaceQueryRequest(String question, UUID conversationId) {}