package com.aiworkspace.aiworkspace.repository;

import com.aiworkspace.aiworkspace.entity.Workspace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WorkspaceRepository extends JpaRepository<Workspace, UUID> {
}