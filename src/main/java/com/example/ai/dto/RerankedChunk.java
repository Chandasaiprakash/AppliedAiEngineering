package com.example.ai.dto;

public record RerankedChunk(

        String chunkId,

        String content,

        String source,

        String pageNumber,

        Long semanticRank,

        Long lexicalRank,

        double originalRrfScore,

        double rerankScore,

        int finalRank

) {}