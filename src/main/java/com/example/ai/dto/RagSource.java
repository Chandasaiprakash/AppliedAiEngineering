package com.example.ai.dto;

public record RagSource(

        String reference,

        String source,

        String pageNumber,

        String chunkId,

        Double similarityScore

) {}