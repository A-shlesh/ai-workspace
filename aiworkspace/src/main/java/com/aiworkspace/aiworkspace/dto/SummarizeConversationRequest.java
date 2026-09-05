package com.aiworkspace.aiworkspace.dto;

import java.util.List;

public record SummarizeConversationRequest(List<ConversationMessageDto> messages) {}