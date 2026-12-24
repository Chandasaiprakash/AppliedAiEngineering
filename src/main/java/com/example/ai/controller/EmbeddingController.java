package com.example.ai.controller;

import com.example.ai.dto.SimilarityRequest;
import com.example.ai.service.TextEmbeddingService;
import com.example.ai.util.VectorSimilarity;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/embeddings")
public class EmbeddingController {

    private final TextEmbeddingService embeddingService;

    public EmbeddingController(
            TextEmbeddingService embeddingService) {

        this.embeddingService = embeddingService;
    }

    @PostMapping("/similarity")
    public Map<String, Object> calculateSimilarity(
            @Valid @RequestBody SimilarityRequest request) {

        float[] vectorA =
                embeddingService.generateEmbedding(
                        request.textA());

        float[] vectorB =
                embeddingService.generateEmbedding(
                        request.textB());

        double similarity =
                VectorSimilarity.cosineSimilarity(
                        vectorA, vectorB);

        return Map.of(
                "dimensions", vectorA.length,
                "similarity", similarity,
                "textA", request.textA(),
                "textB", request.textB()
        );
    }
}