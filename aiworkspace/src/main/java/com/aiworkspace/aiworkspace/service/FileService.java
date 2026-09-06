package com.aiworkspace.aiworkspace.service;

import com.aiworkspace.aiworkspace.entity.FileMetadata;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.entity.Workspace;
import com.aiworkspace.aiworkspace.entity.WorkspaceRole;
import com.aiworkspace.aiworkspace.exception.FileNotFoundException;
import com.aiworkspace.aiworkspace.repository.FileRepository;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.http.Method;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class FileService {

    private static final Logger log = LoggerFactory.getLogger(FileService.class);

    private final MinioClient minioClient;
    private final FileRepository fileRepository;
    private final WorkspaceService workspaceService;
    private final FileIngestionService fileIngestionService;

    @Value("${minio.bucket}")
    private String bucketName;

    public FileService(MinioClient minioClient,
                       FileRepository fileRepository,
                       WorkspaceService workspaceService,
                       FileIngestionService fileIngestionService) {
        this.minioClient = minioClient;
        this.fileRepository = fileRepository;
        this.workspaceService = workspaceService;
        this.fileIngestionService = fileIngestionService;
    }

    public FileMetadata uploadFile(UUID workspaceId, MultipartFile multipartFile, User currentUser) {

        Workspace workspace = workspaceService.getWorkspaceById(workspaceId);

        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR);

        if (multipartFile.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }
        if (multipartFile.getOriginalFilename() == null || multipartFile.getOriginalFilename().isBlank()) {
            throw new IllegalArgumentException("File name is required");
        }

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

        FileMetadata saved = fileRepository.save(fileMetadata);

        log.info("File uploaded: workspaceId={}, fileId={}, filename={}, sizeBytes={}",
                workspaceId, saved.getId(), saved.getOriginalFilename(), saved.getSizeBytes());

        fileIngestionService.triggerIngestion(saved);

        return saved;
    }

    public List<FileMetadata> listFiles(UUID workspaceId, User currentUser) {

        workspaceService.getWorkspaceById(workspaceId);

        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        return fileRepository.findByWorkspace_IdOrderByCreatedAtDesc(workspaceId);
    }

    public String getDownloadUrl(UUID workspaceId, UUID fileId, User currentUser) {

        workspaceService.getWorkspaceById(workspaceId);

        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR, WorkspaceRole.VIEWER);

        FileMetadata file = fileRepository.findByIdAndWorkspace_Id(fileId, workspaceId)
                .orElseThrow(() -> new FileNotFoundException("File not found"));

        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(bucketName)
                            .object(file.getStorageKey())
                            .expiry(10, TimeUnit.MINUTES)
                            .build()
            );
        } catch (Exception e) {
            log.error("Presigned URL generation failed for file {}: {}", fileId, e.getMessage());
            throw new RuntimeException("Failed to generate download URL");
        }
    }

    public void deleteFile(UUID workspaceId, UUID fileId, User currentUser) {

        workspaceService.getWorkspaceById(workspaceId);

        workspaceService.requireRole(workspaceId, currentUser.getId(),
                WorkspaceRole.OWNER, WorkspaceRole.EDITOR);

        FileMetadata file = fileRepository.findByIdAndWorkspace_Id(fileId, workspaceId)
                .orElseThrow(() -> new FileNotFoundException("File not found"));

        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(file.getStorageKey())
                            .build()
            );
        } catch (Exception e) {
            log.error("MinIO delete failed for file {}: {}", fileId, e.getMessage());
            throw new RuntimeException("File deletion failed");
        }

        try {
            fileRepository.delete(file);
            log.info("File deleted: workspaceId={}, fileId={}", workspaceId, fileId);
        } catch (Exception e) {
            log.error("MinIO object removed but DB row delete failed for fileId={}: {}", fileId, e.getMessage());
            throw new RuntimeException("File deletion partially failed — contact support");
        }
    }

    public FileMetadata getFileForInternalUse(UUID fileId, UUID workspaceId) {
        return fileRepository.findByIdAndWorkspace_Id(fileId, workspaceId).orElse(null);
    }

    public FileMetadata createFileVersion(UUID workspaceId, UUID parentFileId, String storageKey,
                                          String originalFilename, String contentType, Long sizeBytes) {

        FileMetadata parent = fileRepository.findByIdAndWorkspace_Id(parentFileId, workspaceId)
                .orElseThrow(() -> new FileNotFoundException("Parent file not found"));

        Workspace workspace = workspaceService.getWorkspaceById(workspaceId);

        FileMetadata version = new FileMetadata();
        version.setRootFileId(parent.getRootFileId());
        version.setWorkspace(workspace);
        version.setUploadedBy(parent.getUploadedBy());
        version.setOriginalFilename(originalFilename);
        version.setStorageKey(storageKey);
        version.setContentType(contentType);
        version.setSizeBytes(sizeBytes);
        version.setParentFileId(parentFileId);

        FileMetadata saved = fileRepository.save(version);
        saved.setRootFileId(saved.getId());
        saved = fileRepository.save(saved);
        fileIngestionService.triggerIngestion(saved);
        return saved;
    }
}