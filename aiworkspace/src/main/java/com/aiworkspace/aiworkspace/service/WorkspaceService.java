package com.aiworkspace.aiworkspace.service;

import java.util.List;
import java.util.UUID;
import com.aiworkspace.aiworkspace.exception.ForbiddenException;
import com.aiworkspace.aiworkspace.exception.WorkspaceNotFoundException;
import java.util.Arrays;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.Workspace;
import com.aiworkspace.aiworkspace.entity.WorkspaceMember;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.repository.WorkspaceMemberRepository;
import com.aiworkspace.aiworkspace.repository.WorkspaceRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;

    public WorkspaceService(WorkspaceRepository workspaceRepository,
                            WorkspaceMemberRepository workspaceMemberRepository) {
        this.workspaceRepository = workspaceRepository;
        this.workspaceMemberRepository = workspaceMemberRepository;
    }

    @Transactional
    @CacheEvict(value = "workspaces", key = "#creator.id")
    public Workspace createWorkspace(String name, User creator) {
        Workspace workspace = new Workspace();
        workspace.setName(name);
        workspace.setOwner(creator);
        workspaceRepository.save(workspace);

        WorkspaceMember member = new WorkspaceMember();
        member.setWorkspace(workspace);
        member.setUser(creator);
        member.setRole(WorkspaceRole.OWNER);
        workspaceMemberRepository.save(member);

        return workspace;
    }

    @Cacheable(value = "workspace", key = "#id")
    public Workspace getWorkspaceById(UUID id) {
        return workspaceRepository.findById(id)
                .orElseThrow(() -> new WorkspaceNotFoundException("Workspace not found"));
    }

    @Cacheable(value = "workspaces", key = "#userId")
    public List<WorkspaceMember> getMembershipsForUser(UUID userId) {
        return workspaceMemberRepository.findByUserId(userId);
    }

    @Transactional
    @CacheEvict(value = "workspace", key = "#id")
    public Workspace renameWorkspace(UUID id, String newName) {
        Workspace workspace = getWorkspaceById(id);
        workspace.setName(newName);
        return workspaceRepository.save(workspace);
    }

    @Transactional
    @CacheEvict(value = "workspace", key = "#id")
    public void deleteWorkspace(UUID id) {
        Workspace workspace = getWorkspaceById(id);
        workspaceMemberRepository.deleteAll(workspaceMemberRepository.findByWorkspaceId(id));
        workspaceRepository.delete(workspace);
    }

    public WorkspaceMember requireRole(UUID workspaceId, UUID userId, WorkspaceRole... allowed) {
        WorkspaceMember member = workspaceMemberRepository
                .findByWorkspaceIdAndUserId(workspaceId, userId)
                .orElseThrow(() -> new ForbiddenException("You are not a member of this workspace"));

        boolean allowedRole = Arrays.asList(allowed).contains(member.getRole());
        if (!allowedRole) {
            throw new ForbiddenException("You do not have permission to perform this action");
        }

        return member;
    }
}