package com.example.ai.service;

import com.example.ai.dto.RetrievedChunk;

import lombok.RequiredArgsConstructor;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStoreRetriever;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class KnowledgeRetrievalService {

    private final VectorStoreRetriever retriever;

    public List<RetrievedChunk> search(
            String query,
            String tenantId) {

        // 1. Construct metadata filter
        FilterExpressionBuilder filters =
                new FilterExpressionBuilder();

        var tenantFilter = filters
                .eq("tenant_id", tenantId)
                .build();

        // 2. Construct vector search request
        SearchRequest searchRequest =
                SearchRequest.builder()

                        .query(query)

                        .topK(5)

                        .similarityThreshold(0.0)

                        .filterExpression(tenantFilter)

                        .build();

        // 3. Search vector database
        List<Document> documents =
                retriever.similaritySearch(searchRequest);

        // 4. Map retrieved documents
        return documents.stream()
                .map(this::toRetrievedChunk)
                .toList();
    }

    private RetrievedChunk toRetrievedChunk(
            Document document) {

        Map<String, Object> metadata =
                document.getMetadata();

        return new RetrievedChunk(
                document.getId(),
                document.getText(),
                asString(metadata.get("source")),
                asString(metadata.get("page_number")),
                asString(metadata.get("document_id")),
                document.getScore()
        );
    }

    private String asString(Object value) {

        return value == null
                ? null
                : value.toString();
    }
}