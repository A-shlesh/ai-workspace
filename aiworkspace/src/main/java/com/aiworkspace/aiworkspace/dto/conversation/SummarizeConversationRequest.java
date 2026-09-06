package com.aiworkspace.aiworkspace.dto.conversation;

import java.util.List;

public record SummarizeConversationRequest(List<ConversationMessageDto> messages) {}