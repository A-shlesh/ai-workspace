package com.aiworkspace.aiworkspace.service;

import com.aiworkspace.aiworkspace.entity.FileMetadata;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.Workspace;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.repository.FileRepository;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@Service
public class FileService {

    private static final Logger log = LoggerFactory.getLogger(FileService.class);

    private final MinioClient minioClient;
    private final FileRepository fileRepository;
    private final WorkspaceService workspaceService;

    @Value("${minio.bucket}")
    private String bucketName;

    public FileService(MinioClient minioClient,
                       FileRepository fileRepository,
                       WorkspaceService workspaceService) {
        this.minioClient = minioClient;
        this.fileRepository = fileRepository;
        this.workspaceService = workspaceService;
    }

    public FileMetadata uploadFile(UUID workspaceId, MultipartFile multipartFile, User currentUser) {

        Workspace workspace = workspaceService.getWorkspaceById(workspaceId);

        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR);

        String storageKey = workspaceId + "/" + UUID.randomUUID() + "-" + multipartFile.getOriginalFilename();

        try {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(storageKey)
                            .stream(multipartFile.getInputStream(), multipartFile.getSize(), -1)
                            .contentType(multipartFile.getContentType())
                            .build()
            );
        } catch (Exception e) {
            log.error("MinIO upload failed for workspace {}: {}", workspaceId, e.getMessage());
            throw new RuntimeException("File upload failed");
        }

        FileMetadata fileMetadata = new FileMetadata();
        fileMetadata.setWorkspace(workspace);
        fileMetadata.setUploadedBy(currentUser);
        fileMetadata.setOriginalFilename(multipartFile.getOriginalFilename());
        fileMetadata.setStorageKey(storageKey);
        fileMetadata.setContentType(multipartFile.getContentType());
        fileMetadata.setSizeBytes(multipartFile.getSize());

        return fileRepository.save(fileMetadata);
    }
}