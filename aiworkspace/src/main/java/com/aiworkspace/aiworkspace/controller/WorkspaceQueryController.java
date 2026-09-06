package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.ai.AiQueryRequest;
import com.aiworkspace.aiworkspace.dto.ai.AiQueryResponse;
import com.aiworkspace.aiworkspace.dto.conversation.ConversationSearchResult;
import com.aiworkspace.aiworkspace.dto.ai.MessageSource;
import com.aiworkspace.aiworkspace.dto.workspace.WorkspaceQueryRequest;
import com.aiworkspace.aiworkspace.entity.Conversation;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.service.AiServiceClient;
import com.aiworkspace.aiworkspace.service.ConversationService;
import com.aiworkspace.aiworkspace.service.CurrentUserService;
import com.aiworkspace.aiworkspace.service.WorkspaceService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;
import com.aiworkspace.aiworkspace.dto.conversation.ConversationSummary;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/workspaces/{workspaceId}")
public class WorkspaceQueryController {

    private static final Logger log = LoggerFactory.getLogger(WorkspaceQueryController.class);

    private final WorkspaceService workspaceService;
    private final AiServiceClient aiServiceClient;
    private final CurrentUserService currentUserService;
    private final ConversationService conversationService;

    public WorkspaceQueryController(WorkspaceService workspaceService,
                                    AiServiceClient aiServiceClient,
                                    CurrentUserService currentUserService,
                                    ConversationService conversationService) {
        this.workspaceService = workspaceService;
        this.aiServiceClient = aiServiceClient;
        this.currentUserService = currentUserService;
        this.conversationService = conversationService;
    }

    @PostMapping("/query")
    public AiQueryResponse query(@PathVariable UUID workspaceId,
                                 @Valid @RequestBody WorkspaceQueryRequest request) {

        workspaceService.getWorkspaceById(workspaceId);

        User currentUser = currentUserService.getCurrentUser();

        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        Conversation conversation = conversationService.resolveConversation(workspaceId, request.conversationId(), currentUser);
        conversationService.saveMessage(conversation, "user", request.question(), null, null);

        log.info("Query received: workspaceId={}, conversationId={}, userId={}",
                workspaceId, conversation.getId(), currentUser.getId());

        AiQueryResponse response = aiServiceClient.query(new AiQueryRequest(request.question(), workspaceId.toString()));

        List<MessageSource> sources = response.sources().stream()
                .map(s -> new MessageSource(s.fileId(), s.chunkIndex(), s.text()))
                .toList();
        conversationService.saveMessage(conversation, "assistant", response.answer(), response.responseType(), sources);

        log.info("Query answered: workspaceId={}, conversationId={}, responseType={}, sourceCount={}",
                workspaceId, conversation.getId(), response.responseType(), sources.size());

        return response;
    }

    @GetMapping("/conversations/search")
    public List<ConversationSearchResult> searchConversations(@PathVariable UUID workspaceId,
                                                              @RequestParam(name = "q", required = false) String query) {

        workspaceService.getWorkspaceById(workspaceId);

        User currentUser = currentUserService.getCurrentUser();

        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        return conversationService.searchMessages(workspaceId, query);
    }

    @GetMapping("/conversations")
    public List<ConversationSummary> listConversations(@PathVariable UUID workspaceId) {

        workspaceService.getWorkspaceById(workspaceId);

        User currentUser = currentUserService.getCurrentUser();

        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        return conversationService.listConversations(workspaceId).stream()
                .map(c -> new ConversationSummary(c.getId(), c.getTitle(), c.getCreatedAt(), c.getUpdatedAt()))
                .toList();
    }
}