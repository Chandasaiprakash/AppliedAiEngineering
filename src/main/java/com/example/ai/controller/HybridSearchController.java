package com.example.ai.controller;

import com.example.ai.dto.KnowledgeSearchRequest;
import com.example.ai.dto.HybridSearchResult;
import com.example.ai.service.HybridSearchService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/knowledge")
@RequiredArgsConstructor
public class HybridSearchController {

    private final HybridSearchService hybridSearchService;

    @PostMapping("/hybrid-search")
    public List<HybridSearchResult> search(
            @Valid @RequestBody KnowledgeSearchRequest request) {

        // Local development only.
        // Derive this from Spring Security in production.
        String tenantId = "local-dev";

        return hybridSearchService.search(
                request.query(),
                tenantId
        );
    }
}