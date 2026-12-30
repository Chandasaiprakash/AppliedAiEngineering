package com.example.ai.dto;

import java.util.UUID;

public record DocumentIngestionResponse(UUID jobId, String documentId, String fileName,
                                        String status, int attempts, int chunkCount) {}
