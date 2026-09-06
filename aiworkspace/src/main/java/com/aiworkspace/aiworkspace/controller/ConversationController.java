package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.conversation.ConversationMessageDto;
import com.aiworkspace.aiworkspace.dto.conversation.ConversationMessageResponse;
import com.aiworkspace.aiworkspace.dto.conversation.SummarizeConversationRequest;
import com.aiworkspace.aiworkspace.dto.conversation.SummarizeConversationResponse;
import com.aiworkspace.aiworkspace.entity.Conversation;
import com.aiworkspace.aiworkspace.entity.Message;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.service.AiServiceClient;
import com.aiworkspace.aiworkspace.service.ConversationService;
import com.aiworkspace.aiworkspace.service.CurrentUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/conversations/{conversationId}")
public class ConversationController {

    private static final Logger log = LoggerFactory.getLogger(ConversationController.class);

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

    @GetMapping("/messages")
    public List<ConversationMessageResponse> getMessages(@PathVariable UUID conversationId) {
        User currentUser = currentUserService.getCurrentUser();
        conversationService.getConversationForUser(conversationId, currentUser);

        return conversationService.listMessages(conversationId).stream()
                .map(m -> new ConversationMessageResponse(
                        m.getId(), m.getRole(), m.getContent(), m.getResponseType(), m.getSources(), m.getCreatedAt()))
                .toList();
    }

    @PostMapping("/summarize")
    public SummarizeConversationResponse summarize(@PathVariable UUID conversationId) {
        User currentUser = currentUserService.getCurrentUser();
        Conversation conversation = conversationService.getConversationForUser(conversationId, currentUser);

        List<Message> messages = conversationService.listMessages(conversationId);
        if (messages.isEmpty()) {
            log.info("Conversation summarize skipped (empty): conversationId={}", conversationId);
            return new SummarizeConversationResponse("Nothing to summarize yet.");
        }

        log.info("Conversation summarize requested: conversationId={}, messageCount={}", conversationId, messages.size());

        List<ConversationMessageDto> dtoMessages = messages.stream()
                .map(m -> new ConversationMessageDto(m.getRole(), m.getContent()))
                .toList();

        return aiServiceClient.summarizeConversation(new SummarizeConversationRequest(dtoMessages));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteConversation(@PathVariable UUID conversationId) {
        User currentUser = currentUserService.getCurrentUser();
        conversationService.deleteConversation(conversationId, currentUser);
        return ResponseEntity.noContent().build();
    }
}