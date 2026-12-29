package com.example.ai.controller;

import com.example.ai.dto.DocumentIngestionResponse;
import com.example.ai.service.DocumentIngestionService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/knowledge/documents")
@RequiredArgsConstructor
public class DocumentIngestionController {

    private final DocumentIngestionService ingestionService;
    private final com.example.ai.security.CurrentUserService users;

    @PostMapping(
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public DocumentIngestionResponse upload(
            @RequestPart("file") MultipartFile file)
            throws IOException {

        return ingestionService.ingest(file, users.getCurrentUser());
    }
}