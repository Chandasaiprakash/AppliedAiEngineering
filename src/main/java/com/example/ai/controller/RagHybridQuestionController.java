package com.example.ai.controller;

import com.example.ai.dto.RagQuestionRequest;
import com.example.ai.dto.RagAnswerResponse;

import com.example.ai.service.RagHybridAnswerService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/knowledge")
@RequiredArgsConstructor
public class RagHybridQuestionController {

    private final RagHybridAnswerService ragHybridAnswerService;

    @PostMapping("/hybridask")
    public RagAnswerResponse ask(
            @Valid @RequestBody RagQuestionRequest request) {

        // Local development only.
        // Production: resolve from authenticated tenant context.

        String tenantId = "local-dev";

        return ragHybridAnswerService.ask(
                request.question(),
                tenantId
        );
    }
}