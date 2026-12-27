package com.example.ai.dto;

public record HybridSearchResult(

        String chunkId,

        String content,

        String source,

        String pageNumber,

        Long semanticRank,

        Long lexicalRank,

        double rrfScore

) {}