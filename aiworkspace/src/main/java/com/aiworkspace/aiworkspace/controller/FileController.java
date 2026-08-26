package com.aiworkspace.aiworkspace.controller;

import com.aiworkspace.aiworkspace.dto.FileUploadResponse;
import com.aiworkspace.aiworkspace.entity.FileMetadata;
import com.aiworkspace.aiworkspace.entity.User;
import com.aiworkspace.aiworkspace.service.CurrentUserService;
import com.aiworkspace.aiworkspace.service.FileService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/workspaces/{workspaceId}/files")
public class FileController {

    private final FileService fileService;
    private final CurrentUserService currentUserService;

    public FileController(FileService fileService, CurrentUserService currentUserService) {
        this.fileService = fileService;
        this.currentUserService = currentUserService;
    }

    @PostMapping
    public ResponseEntity<FileUploadResponse> uploadFile(
            @PathVariable UUID workspaceId,
            @RequestParam("file") MultipartFile file) {

        User currentUser = currentUserService.getCurrentUser();
        FileMetadata saved = fileService.uploadFile(workspaceId, file, currentUser);

        return ResponseEntity.status(HttpStatus.CREATED).body(FileUploadResponse.from(saved));
    }
}