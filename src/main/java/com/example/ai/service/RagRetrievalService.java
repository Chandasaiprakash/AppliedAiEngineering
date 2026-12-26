package com.example.ai.service;

import lombok.RequiredArgsConstructor;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RagRetrievalService {

    private final VectorStore vectorStore;

    @Value("${app.rag.top-k:8}")
    private int topK;

    @Value("${app.rag.similarity-threshold:0.35}")
    private double similarityThreshold;

    public List<Document> retrieve(
            String question,
            String tenantId) {

        FilterExpressionBuilder filters =
                new FilterExpressionBuilder();

        var tenantFilter = filters
                .eq("tenant_id", tenantId)
                .build();

        SearchRequest request =
                SearchRequest.builder()

                        .query(question)

                        .topK(topK)

                        .similarityThreshold(
                                similarityThreshold
                        )

                        .filterExpression(tenantFilter)

                        .build();

        return vectorStore.similaritySearch(request);
    }
}