package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.workspace.WorkspaceRequest;
import com.aiworkspace.aiworkspace.dto.workspace.WorkspaceResponse;
import com.aiworkspace.aiworkspace.dto.workspace.WorkspaceMemberResponse;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.Workspace;
import com.aiworkspace.aiworkspace.entity.WorkspaceMember;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.service.CurrentUserService;
import com.aiworkspace.aiworkspace.service.WorkspaceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.aiworkspace.aiworkspace.dto.workspace.AddMemberRequest;
import org.springframework.http.HttpStatus;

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

    @PostMapping("/{id}/members")
    public ResponseEntity<Void> addMember(@PathVariable UUID id,
                                          @Valid @RequestBody AddMemberRequest request) {
        User user = currentUserService.getCurrentUser();
        workspaceService.addMember(id, user.getId(), request.userId(), request.role());
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<List<WorkspaceMemberResponse>> listMembers(@PathVariable UUID id) {
        User user = currentUserService.getCurrentUser();
        workspaceService.getWorkspaceById(id);
        workspaceService.requireRole(id, user.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        List<WorkspaceMember> members = workspaceService.getMembers(id);
        List<WorkspaceMemberResponse> response = members.stream()
                .map(m -> new WorkspaceMemberResponse(m.getUser().getId(), m.getRole().name(), m.getCreatedAt()))
                .toList();

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}/members/{userId}")
    public ResponseEntity<Void> removeMember(@PathVariable UUID id, @PathVariable UUID userId) {
        User user = currentUserService.getCurrentUser();
        workspaceService.removeMember(id, user.getId(), userId);
        return ResponseEntity.noContent().build();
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
        workspaceService.getWorkspaceById(id);
        workspaceService.requireRole(id, user.getId(), WorkspaceRole.OWNER);

        Workspace workspace = workspaceService.renameWorkspace(id, request.name());

        return ResponseEntity.ok(toResponse(workspace, WorkspaceRole.OWNER));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        User user = currentUserService.getCurrentUser();
        workspaceService.getWorkspaceById(id);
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