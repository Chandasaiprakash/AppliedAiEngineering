package com.example.ai.agent.dto;

public record DocumentStatusResult(String jobId, String fileName, String status,
                                   Integer attempts, Integer chunkCount) {
    public static DocumentStatusResult unavailable(String status) {
        return new DocumentStatusResult(null, null, status, null, null);
    }
}
