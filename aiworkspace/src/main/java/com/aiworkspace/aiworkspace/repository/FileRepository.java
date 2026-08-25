package com.aiworkspace.aiworkspace.repository;

import com.aiworkspace.aiworkspace.entity.FileMetadata;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FileRepository extends JpaRepository<FileMetadata, UUID> {

    List<FileMetadata> findByWorkspaceId(UUID workspaceId);
}