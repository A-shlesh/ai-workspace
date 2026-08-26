package com.aiworkspace.aiworkspace.repository;

import com.aiworkspace.aiworkspace.entity.FileMetadata;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FileRepository extends JpaRepository<FileMetadata, UUID> {

    List<FileMetadata> findByWorkspace_IdOrderByCreatedAtDesc(UUID workspaceId);

    Optional<FileMetadata> findByIdAndWorkspace_Id(UUID fileId, UUID workspaceId);
}