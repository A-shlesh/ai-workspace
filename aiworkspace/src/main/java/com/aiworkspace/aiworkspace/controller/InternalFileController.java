package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.file.CreateFileVersionRequest;
import com.aiworkspace.aiworkspace.dto.file.CreateFileVersionResponse;
import com.aiworkspace.aiworkspace.dto.file.InternalFileResponse;
import com.aiworkspace.aiworkspace.entity.FileMetadata;
import com.aiworkspace.aiworkspace.service.FileService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/internal/files")
public class InternalFileController {

    private final FileService fileService;

    public InternalFileController(FileService fileService) {
        this.fileService = fileService;
    }

    @GetMapping("/{fileId}")
    public ResponseEntity<InternalFileResponse> getFile(
            @PathVariable UUID fileId,
            @RequestParam("workspaceId") UUID workspaceId) {

        FileMetadata file = fileService.getFileForInternalUse(fileId, workspaceId);
        if (file == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(new InternalFileResponse(
                file.getId(), file.getWorkspace().getId(), file.getStorageKey(),
                file.getOriginalFilename(), file.getContentType()
        ));
    }

    @PostMapping
    public ResponseEntity<CreateFileVersionResponse> createVersion(@RequestBody CreateFileVersionRequest req) {
        FileMetadata created = fileService.createFileVersion(
                req.workspaceId(), req.parentFileId(), req.storageKey(),
                req.originalFilename(), req.contentType(), req.sizeBytes()
        );
        return ResponseEntity.ok(new CreateFileVersionResponse(
                created.getId(), created.getStorageKey(), created.getIndexStatus().name()
        ));
    }
}