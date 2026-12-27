package com.example.ai.service;

import com.example.ai.dto.HybridSearchResult;
import com.example.ai.dto.RerankedChunk;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdvancedRetrievalService {

    private final HybridSearchService hybridSearchService;

    private final LightweightReranker reranker;

    public List<RerankedChunk> retrieve(
            String query,
            String tenantId) {

        // First stage: broad hybrid retrieval
        List<HybridSearchResult> candidates =
                hybridSearchService.search(query, tenantId);

        // Second stage: rerank candidates
        return reranker.rerank(
                query,
                candidates,
                5
        );
    }
}
