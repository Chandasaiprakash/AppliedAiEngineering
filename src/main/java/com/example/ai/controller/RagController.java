package com.example.ai.controller;

import com.example.ai.evaluation.RagEvaluationService;
import com.example.ai.evaluation.EvaluationReport;
import com.example.ai.security.CurrentUserService;
import com.example.ai.security.UserContext;
import com.example.ai.service.RagService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/rag")
@RequiredArgsConstructor
public class RagController {

    private final RagService ragService;
    private final RagEvaluationService evaluationService;

    private final CurrentUserService currentUserService;

    @PostMapping("/ask")
    public AskResponse ask(
            @Valid @RequestBody AskRequest request) {

        UserContext user =
                currentUserService.getCurrentUser();

        RagService.RagResult result =
                ragService.ask(
                        user,
                        request.question()
                );

        return new AskResponse(
                result.answer(),
                result.abstained(),
                result.citationSources()
        );
    }



    @PostMapping("/evaluate")
    public ResponseEntity<EvaluationReport> evaluate(
            @Valid @RequestBody EvaluateRequest request
    ) {

        EvaluationReport report =
                evaluationService.evaluate(
                        currentUserService.getCurrentUser(),
                        request.question(),
                        request.expectedAbstention()
                );

        return ResponseEntity.ok(report);
    }

    public record AskRequest(
            @NotBlank
            @Size(max = 2000)
            String question
    ) {}

    public record EvaluateRequest(
            @NotBlank @Size(max = 2000) String question,
            boolean expectedAbstention
    ) {}

    public record AskResponse(
            String answer,
            boolean abstained,
            Map<String, String> sources
    ) {}

    public record SourceReference(
            String citationId,
            String sourceId
    ) {}
}