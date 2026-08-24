package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.WorkspaceRequest;
import com.aiworkspace.aiworkspace.dto.WorkspaceResponse;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.Workspace;
import com.aiworkspace.aiworkspace.entity.WorkspaceMember;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.exception.WorkspaceNotFoundException;
import com.aiworkspace.aiworkspace.repository.WorkspaceMemberRepository;
import com.aiworkspace.aiworkspace.repository.WorkspaceRepository;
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
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final CurrentUserService currentUserService;

    public WorkspaceController(WorkspaceService workspaceService,
                               WorkspaceRepository workspaceRepository,
                               WorkspaceMemberRepository workspaceMemberRepository,
                               CurrentUserService currentUserService) {
        this.workspaceService = workspaceService;
        this.workspaceRepository = workspaceRepository;
        this.workspaceMemberRepository = workspaceMemberRepository;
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
        List<WorkspaceMember> memberships = workspaceMemberRepository.findByUserId(user.getId());

        List<WorkspaceResponse> response = memberships.stream()
                .map(m -> toResponse(m.getWorkspace(), m.getRole()))
                .toList();

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkspaceResponse> getOne(@PathVariable UUID id) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspaceOrThrow(id);

        WorkspaceMember member = workspaceService.requireRole(id, user.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        return ResponseEntity.ok(toResponse(workspace, member.getRole()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<WorkspaceResponse> rename(@PathVariable UUID id,
                                                    @Valid @RequestBody WorkspaceRequest request) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspaceOrThrow(id);

        workspaceService.requireRole(id, user.getId(), WorkspaceRole.OWNER);

        workspace.setName(request.name());
        workspaceRepository.save(workspace);

        return ResponseEntity.ok(toResponse(workspace, WorkspaceRole.OWNER));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        User user = currentUserService.getCurrentUser();
        Workspace workspace = findWorkspaceOrThrow(id);

        workspaceService.requireRole(id, user.getId(), WorkspaceRole.OWNER);

        workspaceMemberRepository.deleteAll(workspaceMemberRepository.findByWorkspaceId(id));
        workspaceRepository.delete(workspace);

        return ResponseEntity.noContent().build();
    }

    private Workspace findWorkspaceOrThrow(UUID id) {
        return workspaceRepository.findById(id)
                .orElseThrow(() -> new WorkspaceNotFoundException("Workspace not found"));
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