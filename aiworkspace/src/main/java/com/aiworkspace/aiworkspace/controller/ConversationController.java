package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.ConversationMessageDto;
import com.aiworkspace.aiworkspace.dto.SummarizeConversationRequest;
import com.aiworkspace.aiworkspace.dto.SummarizeConversationResponse;
import com.aiworkspace.aiworkspace.entity.Conversation;
import com.aiworkspace.aiworkspace.entity.Message;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.service.AiServiceClient;
import com.aiworkspace.aiworkspace.service.ConversationService;
import com.aiworkspace.aiworkspace.service.CurrentUserService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/conversations/{conversationId}")
public class ConversationController {

    private final ConversationService conversationService;
    private final AiServiceClient aiServiceClient;
    private final CurrentUserService currentUserService;

    public ConversationController(ConversationService conversationService,
                                  AiServiceClient aiServiceClient,
                                  CurrentUserService currentUserService) {
        this.conversationService = conversationService;
        this.aiServiceClient = aiServiceClient;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/summarize")
    public SummarizeConversationResponse summarize(@PathVariable UUID conversationId) {
        User currentUser = currentUserService.getCurrentUser();
        Conversation conversation = conversationService.getConversationForUser(conversationId, currentUser);

        List<Message> messages = conversationService.listMessages(conversationId);
        if (messages.isEmpty()) {
            return new SummarizeConversationResponse("Nothing to summarize yet.");
        }

        List<ConversationMessageDto> dtoMessages = messages.stream()
                .map(m -> new ConversationMessageDto(m.getRole(), m.getContent()))
                .toList();

        return aiServiceClient.summarizeConversation(new SummarizeConversationRequest(dtoMessages));
    }
}