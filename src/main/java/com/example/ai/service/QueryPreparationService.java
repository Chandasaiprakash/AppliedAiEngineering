package com.example.ai.service;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class QueryPreparationService {

    private final QueryTransformer queryTransformer;

    public String rewrite(String originalQuery) {

        var transformed = queryTransformer.transform(
                new org.springframework.ai.rag.Query(
                        originalQuery
                )
        );

        return transformed.text();
    }
}
