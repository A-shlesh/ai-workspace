package com.aiworkspace.aiworkspace.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record FileUploadResponse(
        UUID id,
        String originalFilename,
        String contentType,
        Long sizeBytes,
        LocalDateTime createdAt
) {
    public static FileUploadResponse from(com.aiworkspace.aiworkspace.entity.FileMetadata file) {
        return new FileUploadResponse(
                file.getId(),
                file.getOriginalFilename(),
                file.getContentType(),
                file.getSizeBytes(),
                file.getCreatedAt()
        );
    }
}