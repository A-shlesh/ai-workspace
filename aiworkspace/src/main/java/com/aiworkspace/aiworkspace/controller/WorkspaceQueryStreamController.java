package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.ai.AiQueryRequest;
import com.aiworkspace.aiworkspace.dto.ai.MessageSource;
import com.aiworkspace.aiworkspace.dto.workspace.WorkspaceQueryRequest;
import com.aiworkspace.aiworkspace.entity.Conversation;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.security.RequestIdFilter;
import com.aiworkspace.aiworkspace.service.ConversationService;
import com.aiworkspace.aiworkspace.service.CurrentUserService;
import com.aiworkspace.aiworkspace.service.WorkspaceService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

@RestController
@RequestMapping("/workspaces/{workspaceId}")
public class WorkspaceQueryStreamController {

    private static final Logger log = LoggerFactory.getLogger(WorkspaceQueryStreamController.class);

    private final WorkspaceService workspaceService;
    private final CurrentUserService currentUserService;
    private final WebClient aiServiceWebClient;
    private final ConversationService conversationService;
    private final ObjectMapper objectMapper;

    public WorkspaceQueryStreamController(WorkspaceService workspaceService,
                                          CurrentUserService currentUserService,
                                          WebClient aiServiceWebClient,
                                          ConversationService conversationService,
                                          ObjectMapper objectMapper) {
        this.workspaceService = workspaceService;
        this.currentUserService = currentUserService;
        this.aiServiceWebClient = aiServiceWebClient;
        this.conversationService = conversationService;
        this.objectMapper = objectMapper;
    }

    @PostMapping(value = "/query/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter queryStream(@PathVariable UUID workspaceId,
                                  @RequestBody WorkspaceQueryRequest request) {

        workspaceService.getWorkspaceById(workspaceId);
        User currentUser = currentUserService.getCurrentUser();
        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        Conversation conversation = conversationService.resolveConversation(workspaceId, request.conversationId(), currentUser);
        conversationService.saveMessage(conversation, "user", request.question(), null, null);

        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        log.info("Stream query started: workspaceId={}, conversationId={}, userId={}",
                workspaceId, conversation.getId(), currentUser.getId());

        SseEmitter emitter = new SseEmitter(300_000L); // 5 min ceiling, generous for LLM latency
        AtomicReference<Disposable> subscriptionRef = new AtomicReference<>();
        AtomicReference<JsonNode> donePayloadRef = new AtomicReference<>();

        Disposable subscription = aiServiceWebClient.post()
                .uri("/internal/query/stream")
                .header(RequestIdFilter.REQUEST_ID_HEADER, requestId)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(new AiQueryRequest(request.question(), workspaceId.toString()))
                .retrieve()
                .bodyToFlux(String.class)
                .subscribe(
                        chunk -> {
                            try {
                                String trimmed = chunk.trim();
                                if (!trimmed.isEmpty()) {
                                    captureDonePayload(trimmed, donePayloadRef);
                                    emitter.send(SseEmitter.event().data(trimmed, MediaType.APPLICATION_JSON));
                                }
                            } catch (Exception e) {
                                emitter.completeWithError(e);
                            }
                        },
                        err -> {
                            log.error("Stream query failed: workspaceId={}, conversationId={}, error={}",
                                    workspaceId, conversation.getId(), err.getMessage());
                            emitter.completeWithError(err);
                        },
                        () -> {
                            persistAssistantMessage(conversation, donePayloadRef.get());
                            log.info("Stream query completed: workspaceId={}, conversationId={}",
                                    workspaceId, conversation.getId());
                            emitter.complete();
                        }
                );
        subscriptionRef.set(subscription);

        emitter.onTimeout(() -> disposeAndComplete(subscriptionRef, emitter));
        emitter.onCompletion(() -> disposeQuietly(subscriptionRef));
        emitter.onError(t -> disposeQuietly(subscriptionRef));

        return emitter;
    }

    private void captureDonePayload(String chunk, AtomicReference<JsonNode> donePayloadRef) {
        try {
            JsonNode node = objectMapper.readTree(chunk);
            if (node.has("type") && "done".equals(node.get("type").asText())) {
                donePayloadRef.set(node);
            }
        } catch (Exception ignored) {

        }
    }

    private void persistAssistantMessage(Conversation conversation, JsonNode donePayload) {
        if (donePayload == null) return;
        String answer = donePayload.path("answer").asText("");
        String responseType = donePayload.hasNonNull("response_type") ? donePayload.get("response_type").asText() : null;
        List<MessageSource> sources = objectMapper.convertValue(
                donePayload.path("sources"), new TypeReference<List<MessageSource>>() {});
        conversationService.saveMessage(conversation, "assistant", answer, responseType, sources);
    }

    private void disposeAndComplete(AtomicReference<Disposable> ref, SseEmitter emitter) {
        disposeQuietly(ref);
        emitter.complete();
    }

    private void disposeQuietly(AtomicReference<Disposable> ref) {
        Disposable s = ref.get();
        if (s != null && !s.isDisposed()) s.dispose();
    }
}