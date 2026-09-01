package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.ConversationSummaryResponse;
import com.aiworkspace.aiworkspace.dto.MessageResponse;
import com.aiworkspace.aiworkspace.entity.Conversation;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.service.ConversationService;
import com.aiworkspace.aiworkspace.service.CurrentUserService;
import com.aiworkspace.aiworkspace.service.WorkspaceService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class ConversationController {

    private final WorkspaceService workspaceService;
    private final ConversationService conversationService;
    private final CurrentUserService currentUserService;

    public ConversationController(WorkspaceService workspaceService,
                                  ConversationService conversationService,
                                  CurrentUserService currentUserService) {
        this.workspaceService = workspaceService;
        this.conversationService = conversationService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/workspaces/{workspaceId}/conversations")
    public List<ConversationSummaryResponse> listConversations(@PathVariable UUID workspaceId) {
        workspaceService.getWorkspaceById(workspaceId);
        User currentUser = currentUserService.getCurrentUser();
        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        return conversationService.listConversations(workspaceId).stream()
                .map(c -> new ConversationSummaryResponse(c.getId(), c.getTitle(), c.getCreatedAt(), c.getUpdatedAt()))
                .toList();
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public List<MessageResponse> listMessages(@PathVariable UUID conversationId) {
        Conversation conversation = conversationService.getConversationById(conversationId);
        User currentUser = currentUserService.getCurrentUser();
        workspaceService.requireRole(conversation.getWorkspace().getId(), currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        return conversationService.listMessages(conversationId).stream()
                .map(m -> new MessageResponse(m.getId(), m.getRole(), m.getContent(), m.getResponseType(), m.getSources(), m.getCreatedAt()))
                .toList();
    }
}