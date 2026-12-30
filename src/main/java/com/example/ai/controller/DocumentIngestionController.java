package com.example.ai.controller;

import com.example.ai.dto.DocumentIngestionResponse;
import com.example.ai.service.DocumentIngestionService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import com.example.ai.service.IngestionJobs;

@RestController
@RequestMapping("/api/v1/knowledge/documents")
@RequiredArgsConstructor
public class DocumentIngestionController {

    private final DocumentIngestionService ingestionService;
    private final com.example.ai.security.CurrentUserService users;

    private final IngestionJobs jobs;

    @GetMapping("/jobs/{id}")
    public DocumentIngestionResponse status(@PathVariable UUID id) {
        return jobs.status(id, users.getCurrentUser());
    }

    @PostMapping(
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<DocumentIngestionResponse> upload(
            @RequestPart("file") MultipartFile file)
            throws IOException {

        var job = ingestionService.ingest(file, users.getCurrentUser());
        if ("COMPLETED".equals(job.status())) return ResponseEntity.ok(job);
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/knowledge/documents/jobs/" + job.jobId()))
                .body(job);
    }
}