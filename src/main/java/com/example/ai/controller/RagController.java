package com.example.ai.controller;

import com.example.ai.evaluation.RagEvaluationService;
import com.example.ai.service.RagService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/rag")
public class RagController {

    private final RagService ragService;
    private final RagEvaluationService evaluationService;

    public RagController(
            RagService ragService,
            RagEvaluationService evaluationService
    ) {
        this.ragService = ragService;
        this.evaluationService = evaluationService;
    }

    @PostMapping("/ask")
    public ResponseEntity<AskResponse> ask(
            @Valid @RequestBody AskRequest request
    ) {

        RagService.RagResult result =
                ragService.ask(
                        request.tenantId(),
                        request.question()
                );

        List<SourceReference> sources =
                result.citationSources()
                        .entrySet()
                        .stream()
                        .map(entry -> new SourceReference(
                                entry.getKey(),
                                entry.getValue()
                        ))
                        .toList();

        AskResponse response = new AskResponse(
                result.answer(),
                result.abstained(),
                result.retrievedDocuments().size(),
                sources
        );

        return ResponseEntity.ok(response);
    }

    @PostMapping("/evaluate")
    public ResponseEntity<RagEvaluationService.EvaluationReport> evaluate(
            @Valid @RequestBody EvaluateRequest request
    ) {

        RagEvaluationService.EvaluationReport report =
                evaluationService.evaluate(
                        request.tenantId(),
                        request.question(),
                        request.expectedAbstention()
                );

        return ResponseEntity.ok(report);
    }

    public record AskRequest(
            @NotBlank String tenantId,
            @NotBlank String question
    ) {}

    public record EvaluateRequest(
            @NotBlank String tenantId,
            @NotBlank String question,
            boolean expectedAbstention
    ) {}

    public record AskResponse(
            String answer,
            boolean abstained,
            int retrievedDocumentCount,
            List<SourceReference> availableSources
    ) {}

    public record SourceReference(
            String citationId,
            String sourceId
    ) {}
}