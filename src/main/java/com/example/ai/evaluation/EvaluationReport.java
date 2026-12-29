package com.example.ai.evaluation;

import java.util.List;

public record EvaluationReport(
        String question,
        String answer,
        int retrievedDocumentCount,
        boolean expectedAbstention,
        boolean actualAbstention,
        boolean abstentionCorrect,
        boolean relevanceEvaluated,
        boolean answerRelevant,
        boolean citationsValid,
        boolean passed,
        List<RagEvaluationService.SourceReference> retrievedSources
) {
    public EvaluationReport {
        retrievedSources = List.copyOf(retrievedSources);
    }
}