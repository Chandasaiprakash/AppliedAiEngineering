package com.example.ai.evaluation;

import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Set;

public class RetrievalMetrics {

    public record Scores(
            double precisionAtK,
            double recallAtK,
            double reciprocalRank
    ) {}

    public Scores evaluate(
            List<Document> retrievedDocuments,
            Set<String> expectedSourceIds,
            int k
    ) {

        if (k <= 0) {
            throw new IllegalArgumentException("K must be positive");
        }

        if (expectedSourceIds == null || expectedSourceIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "Expected source IDs are required for retrieval scoring"
            );
        }

        List<String> rankedSources = retrievedDocuments.stream()
                .map(this::extractSourceId)
                .filter(id -> !id.isBlank())
                .distinct()
                .limit(k)
                .toList();

        long relevantCount = rankedSources.stream()
                .filter(expectedSourceIds::contains)
                .count();

        double precision = relevantCount / (double) k;

        double recall = relevantCount
                / (double) expectedSourceIds.size();

        double reciprocalRank = 0.0;

        for (int i = 0; i < rankedSources.size(); i++) {

            if (expectedSourceIds.contains(rankedSources.get(i))) {
                reciprocalRank = 1.0 / (i + 1);
                break;
            }
        }

        return new Scores(
                precision,
                recall,
                reciprocalRank
        );
    }

    private String extractSourceId(Document document) {

        Object sourceId = document.getMetadata().get("sourceId");

        if (sourceId == null) {
            sourceId = document.getMetadata().get("documentId");
        }

        return sourceId == null ? "" : sourceId.toString();
    }
}