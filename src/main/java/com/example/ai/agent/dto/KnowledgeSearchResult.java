package com.example.ai.agent.dto;

import java.util.List;

public record KnowledgeSearchResult(String status, List<KnowledgeEvidence> evidence) {
    public KnowledgeSearchResult {
        evidence = List.copyOf(evidence);
    }
}
