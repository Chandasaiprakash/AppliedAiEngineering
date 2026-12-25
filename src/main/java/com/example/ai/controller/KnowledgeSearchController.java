package com.example.ai.controller;

import com.example.ai.dto.KnowledgeSearchRequest;
import com.example.ai.dto.RetrievedChunk;
import com.example.ai.service.KnowledgeRetrievalService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/knowledge")
@RequiredArgsConstructor
public class KnowledgeSearchController {

    private final KnowledgeRetrievalService retrievalService;

    @PostMapping("/search")
    public List<RetrievedChunk> search(
            @Valid @RequestBody KnowledgeSearchRequest request) {

        // Local development only.
        // Production must derive this from the authenticated principal.
        String tenantId = "local-dev";

        return retrievalService.search(
                request.query(),
                tenantId
        );
    }
}