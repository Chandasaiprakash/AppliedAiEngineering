package com.example.ai.config;

import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DocumentSplitterConfig {

    @Bean
    public TokenTextSplitter tokenTextSplitter() {

        return TokenTextSplitter.builder()
                .withChunkSize(400)
                .withChunkOverlap(60)
                .withMinChunkSizeChars(150)
                .withMinChunkLengthToEmbed(20)
                .withMaxNumChunks(2000)
                .withKeepSeparator(true)
                .build();
    }
}