package com.example.ai.dto;

public record DocumentIngestionResponse(

        String documentId,

        String fileName,

        int pageCount,

        int chunkCount,

        String status

) {}