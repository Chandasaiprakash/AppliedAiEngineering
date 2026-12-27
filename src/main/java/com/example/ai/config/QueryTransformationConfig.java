package com.example.ai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class QueryTransformationConfig {

    @Bean
    public QueryTransformer queryTransformer(
            ChatClient.Builder builder) {

        return RewriteQueryTransformer.builder()

                .chatClientBuilder(
                        builder.build().mutate()
                )

                .targetSearchSystem("""
                    A PostgreSQL hybrid search system
                    for enterprise banking policy documents.

                    Preserve:
                    - Transaction identifiers
                    - Policy identifiers
                    - Amounts
                    - Dates
                    - Explicit negative conditions

                    Return a concise search query.
                    Do not answer the original question.
                    """)

                .build();
    }
}