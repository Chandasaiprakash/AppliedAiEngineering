package com.example.ai.dto;

public record RetrievedChunk(

        String chunkId,

        String content,

        String source,

        String pageNumber,

        String documentId,

        Double similarityScore

) {}