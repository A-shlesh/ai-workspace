package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.WorkspaceRequest;
import com.aiworkspace.aiworkspace.dto.WorkspaceResponse;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.Workspace;
import com.aiworkspace.aiworkspace.entity.WorkspaceMember;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.service.CurrentUserService;
import com.aiworkspace.aiworkspace.service.WorkspaceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/workspaces")
public class WorkspaceController {

    private final WorkspaceService workspaceService;
    private final CurrentUserService currentUserService;

    public WorkspaceController(WorkspaceService workspaceService,
                               CurrentUserService currentUserService) {
        this.workspaceService = workspaceService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    public ResponseEntity<WorkspaceResponse> create(@Valid @RequestBody WorkspaceRequest request) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = workspaceService.createWorkspace(request.name(), user);
        return ResponseEntity.ok(toResponse(workspace, WorkspaceRole.OWNER));
    }

    @GetMapping
    public ResponseEntity<List<WorkspaceResponse>> listMine() {
        User user = currentUserService.getCurrentUser();
        List<WorkspaceMember> memberships = workspaceService.getMembershipsForUser(user.getId());

        List<WorkspaceResponse> response = memberships.stream()
                .map(m -> toResponse(m.getWorkspace(), m.getRole()))
                .toList();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkspaceResponse> getOne(@PathVariable UUID id) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = workspaceService.getWorkspaceById(id);

        WorkspaceMember member = workspaceService.requireRole(id, user.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        return ResponseEntity.ok(toResponse(workspace, member.getRole()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<WorkspaceResponse> rename(@PathVariable UUID id,
                                                    @Valid @RequestBody WorkspaceRequest request) {
        User user = currentUserService.getCurrentUser();
        workspaceService.requireRole(id, user.getId(), WorkspaceRole.OWNER);

        Workspace workspace = workspaceService.renameWorkspace(id, request.name());

        return ResponseEntity.ok(toResponse(workspace, WorkspaceRole.OWNER));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        User user = currentUserService.getCurrentUser();
        workspaceService.requireRole(id, user.getId(), WorkspaceRole.OWNER);

        workspaceService.deleteWorkspace(id);

        return ResponseEntity.noContent().build();
    }

    private WorkspaceResponse toResponse(Workspace workspace, WorkspaceRole role) {
        return new WorkspaceResponse(
                workspace.getId(),
                workspace.getName(),
                workspace.getOwner().getId(),
                role.name(),
                workspace.getCreatedAt()
        );
    }
}