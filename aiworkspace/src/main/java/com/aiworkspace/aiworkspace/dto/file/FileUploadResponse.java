package com.aiworkspace.aiworkspace.dto.file;

import com.aiworkspace.aiworkspace.entity.IndexStatus;
import java.time.LocalDateTime;
import java.util.UUID;

public record FileUploadResponse(
        UUID id,
        String originalFilename,
        String contentType,
        Long sizeBytes,
        IndexStatus indexStatus,
        UUID parentFileId,
        UUID rootFileId,
        LocalDateTime createdAt
) {
    public static FileUploadResponse from(com.aiworkspace.aiworkspace.entity.FileMetadata file) {
        return new FileUploadResponse(
                file.getId(), file.getOriginalFilename(), file.getContentType(),
                file.getSizeBytes(), file.getIndexStatus(), file.getParentFileId(),
                file.getRootFileId(), file.getCreatedAt()
        );
    }
}