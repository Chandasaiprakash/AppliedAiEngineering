package com.example.ai.controller;

import com.example.ai.dto.KnowledgeSearchRequest;
import com.example.ai.dto.RerankedChunk;
import com.example.ai.service.AdvancedRetrievalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/knowledge")
@RequiredArgsConstructor
public class AdvancedRetrievalController {

    private final AdvancedRetrievalService advancedRetrievalService;

    @PostMapping("/advanced-search")
    public List<RerankedChunk> search(
            @Valid @RequestBody KnowledgeSearchRequest request) {

        // Local development only.
        // Derive this from Spring Security in production.
        String tenantId = "local-dev";

        return advancedRetrievalService.retrieve(
                request.query(),
                tenantId
        );
    }
}