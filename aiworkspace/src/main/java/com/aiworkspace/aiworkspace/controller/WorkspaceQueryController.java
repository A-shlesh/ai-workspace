package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.AiQueryRequest;
import com.aiworkspace.aiworkspace.dto.AiQueryResponse;
import com.aiworkspace.aiworkspace.dto.WorkspaceQueryRequest;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.service.AiServiceClient;
import com.aiworkspace.aiworkspace.service.CurrentUserService;
import com.aiworkspace.aiworkspace.service.WorkspaceService;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/workspaces/{workspaceId}")
public class WorkspaceQueryController {

    private final WorkspaceService workspaceService;
    private final AiServiceClient aiServiceClient;
    private final CurrentUserService currentUserService;

    public WorkspaceQueryController(WorkspaceService workspaceService,
                                    AiServiceClient aiServiceClient,
                                    CurrentUserService currentUserService) {
        this.workspaceService = workspaceService;
        this.aiServiceClient = aiServiceClient;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/query")
    public AiQueryResponse query(@PathVariable UUID workspaceId,
                                 @RequestBody WorkspaceQueryRequest request) {

        // getWorkspaceById throws WorkspaceNotFoundException first → 404
        workspaceService.getWorkspaceById(workspaceId);

        User currentUser = currentUserService.getCurrentUser();

        // requireRole throws ForbiddenException second → 403
        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        return aiServiceClient.query(new AiQueryRequest(request.question(), workspaceId.toString()));
    }
}