package com.aiworkspace.aiworkspace.service;

import java.util.List;
import java.util.UUID;
import com.aiworkspace.aiworkspace.exception.ForbiddenException;
import com.aiworkspace.aiworkspace.exception.WorkspaceNotFoundException;
import com.aiworkspace.aiworkspace.exception.WorkspaceMemberNotFoundException;
import java.util.Arrays;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.Workspace;
import com.aiworkspace.aiworkspace.entity.WorkspaceMember;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.repository.UserRepository;
import com.aiworkspace.aiworkspace.repository.WorkspaceMemberRepository;
import com.aiworkspace.aiworkspace.repository.WorkspaceRepository;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.aiworkspace.aiworkspace.exception.UserNotFoundException;
import com.aiworkspace.aiworkspace.exception.ConflictException;

@Service
public class WorkspaceService {

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final CacheManager cacheManager;
    private final UserRepository userRepository;

    public WorkspaceService(WorkspaceRepository workspaceRepository,
                            WorkspaceMemberRepository workspaceMemberRepository,
                            CacheManager cacheManager, UserRepository userRepository) {
        this.workspaceRepository = workspaceRepository;
        this.workspaceMemberRepository = workspaceMemberRepository;
        this.cacheManager = cacheManager;
        this.userRepository = userRepository;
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
    public Workspace renameWorkspace(UUID id, String newName) {
        Workspace workspace = getWorkspaceById(id);
        workspace.setName(newName);
        Workspace saved = workspaceRepository.save(workspace);

        evictWorkspaceCache(id);
        List<WorkspaceMember> members = workspaceMemberRepository.findByWorkspaceId(id);
        for (WorkspaceMember member : members) {
            evictWorkspacesCache(member.getUser().getId());
        }

        return saved;
    }

    @Transactional
    public void deleteWorkspace(UUID id) {
        Workspace workspace = getWorkspaceById(id);
        List<WorkspaceMember> members = workspaceMemberRepository.findByWorkspaceId(id);
        workspaceMemberRepository.deleteAll(members);
        workspaceRepository.delete(workspace);

        evictWorkspaceCache(id);
        for (WorkspaceMember member : members) {
            evictWorkspacesCache(member.getUser().getId());
        }
    }

    private void evictWorkspaceCache(UUID workspaceId) {
        cacheManager.getCache("workspace").evict(workspaceId);
    }

    private void evictWorkspacesCache(UUID userId) {
        cacheManager.getCache("workspaces").evict(userId);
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

    @Transactional
    public WorkspaceMember addMember(UUID workspaceId, UUID requesterId, UUID targetUserId, WorkspaceRole role) {

        Workspace workspace = getWorkspaceById(workspaceId);

        requireRole(workspaceId, requesterId, WorkspaceRole.OWNER);

        User targetUser = userRepository.findById(targetUserId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        boolean alreadyMember = workspaceMemberRepository
                .findByWorkspaceIdAndUserId(workspaceId, targetUserId)
                .isPresent();
        if (alreadyMember) {
            throw new ConflictException("User is already a member of this workspace");
        }

        WorkspaceMember member = new WorkspaceMember();
        member.setWorkspace(workspace);
        member.setUser(targetUser);
        member.setRole(role);
        workspaceMemberRepository.save(member);

        evictWorkspacesCache(targetUserId);

        return member;
    }

    public List<WorkspaceMember> getMembers(UUID workspaceId) {
        getWorkspaceById(workspaceId);
        return workspaceMemberRepository.findByWorkspaceId(workspaceId);
    }

    @Transactional
    public void removeMember(UUID workspaceId, UUID requesterId, UUID targetUserId) {
        getWorkspaceById(workspaceId);

        requireRole(workspaceId, requesterId, WorkspaceRole.OWNER);

        WorkspaceMember target = workspaceMemberRepository
                .findByWorkspaceIdAndUserId(workspaceId, targetUserId)
                .orElseThrow(() -> new WorkspaceMemberNotFoundException("User is not a member of this workspace"));

        if (target.getRole() == WorkspaceRole.OWNER) {
            throw new ForbiddenException("The workspace owner cannot be removed");
        }

        workspaceMemberRepository.delete(target);
        evictWorkspacesCache(targetUserId);
    }

}