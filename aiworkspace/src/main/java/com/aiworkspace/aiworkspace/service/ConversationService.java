package com.aiworkspace.aiworkspace.service;

import com.aiworkspace.aiworkspace.dto.conversation.ConversationSearchResult;
import com.aiworkspace.aiworkspace.dto.ai.MessageSource;
import com.aiworkspace.aiworkspace.entity.Conversation;
import com.aiworkspace.aiworkspace.entity.Message;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.Workspace;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.exception.ConversationNotFoundException;
import com.aiworkspace.aiworkspace.repository.ConversationRepository;
import com.aiworkspace.aiworkspace.repository.MessageRepository;
import com.aiworkspace.aiworkspace.repository.MessageSearchProjection;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final WorkspaceService workspaceService;

    public ConversationService(ConversationRepository conversationRepository,
                               MessageRepository messageRepository,
                               WorkspaceService workspaceService) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.workspaceService = workspaceService;
    }

    @Transactional
    public Conversation resolveConversation(UUID workspaceId, UUID conversationId, User currentUser) {
        if (conversationId == null) {
            Workspace workspace = workspaceService.getWorkspaceById(workspaceId);
            Conversation conversation = new Conversation();
            conversation.setWorkspace(workspace);
            conversation.setUser(currentUser);
            return conversationRepository.save(conversation);
        }
        return conversationRepository.findByIdAndWorkspace_Id(conversationId, workspaceId)
                .orElseThrow(() -> new ConversationNotFoundException("Conversation not found"));
    }

    @Transactional
    public Message saveMessage(Conversation conversation, String role, String content,
                               String responseType, List<MessageSource> sources) {
        Message message = new Message();
        message.setConversation(conversation);
        message.setRole(role);
        message.setContent(content);
        message.setResponseType(responseType);
        message.setSources(sources);
        messageRepository.save(message);

        conversation.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conversation);

        return message;
    }

    public List<Conversation> listConversations(UUID workspaceId) {
        return conversationRepository.findByWorkspace_IdOrderByCreatedAtDesc(workspaceId);
    }

    public Conversation getConversationById(UUID conversationId) {
        return conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException("Conversation not found"));
    }

    public Conversation getConversationForUser(UUID conversationId, User currentUser) {
        Conversation conversation = getConversationById(conversationId);
        workspaceService.requireRole(conversation.getWorkspace().getId(), currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);
        return conversation;
    }

    @Transactional
    public void deleteConversation(UUID conversationId, User currentUser) {
        Conversation conversation = getConversationById(conversationId);
        workspaceService.requireRole(conversation.getWorkspace().getId(), currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR);

        messageRepository.deleteByConversation_Id(conversationId);
        conversationRepository.delete(conversation);
    }

    public List<Message> listMessages(UUID conversationId) {
        return messageRepository.findByConversation_IdOrderByCreatedAtAsc(conversationId);
    }

    public List<ConversationSearchResult> searchMessages(UUID workspaceId, String query) {
        if (query == null || query.isBlank()) {
            return Collections.emptyList();
        }
        List<MessageSearchProjection> rows = messageRepository.searchMessages(workspaceId, query.trim());
        return rows.stream()
                .map(r -> new ConversationSearchResult(
                        r.getConversationId(),
                        r.getConversationTitle(),
                        r.getMessageId(),
                        r.getRole(),
                        r.getSnippet(),
                        r.getCreatedAt(),
                        r.getRank() == null ? 0.0 : r.getRank()
                ))
                .toList();
    }
}