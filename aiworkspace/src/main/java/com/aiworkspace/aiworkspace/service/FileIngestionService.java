package com.aiworkspace.aiworkspace.service;

import com.aiworkspace.aiworkspace.dto.file.IngestRequest;
import com.aiworkspace.aiworkspace.entity.FileMetadata;
import com.aiworkspace.aiworkspace.entity.IndexStatus;
import com.aiworkspace.aiworkspace.repository.FileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class FileIngestionService {

    private static final Logger log = LoggerFactory.getLogger(FileIngestionService.class);

    private final AiServiceClient aiServiceClient;
    private final FileRepository fileRepository;

    public FileIngestionService(AiServiceClient aiServiceClient, FileRepository fileRepository) {
        this.aiServiceClient = aiServiceClient;
        this.fileRepository = fileRepository;
    }

    @Async
    public void triggerIngestion(FileMetadata file) {
        try {
            aiServiceClient.ingest(new IngestRequest(
                    file.getStorageKey(),
                    file.getId().toString(),
                    file.getWorkspace().getId().toString()
            ));
            file.setIndexStatus(IndexStatus.INDEXED);
        } catch (Exception e) {
            log.error("Ingestion failed for file {}: {}", file.getId(), e.getMessage(), e);
            file.setIndexStatus(IndexStatus.FAILED);
        }
        fileRepository.save(file);
    }
}