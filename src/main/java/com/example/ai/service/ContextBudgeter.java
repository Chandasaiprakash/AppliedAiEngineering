package com.example.ai.service;

import com.example.ai.dto.RerankedChunk;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

@Component
public class ContextBudgeter {

    public List<RerankedChunk> select(
            List<RerankedChunk> rankedChunks,
            int maximumCharacters) {

        if (maximumCharacters <= 0) {
            throw new IllegalArgumentException(
                    "Context budget must be positive"
            );
        }

        List<RerankedChunk> selected = new ArrayList<>();

        Set<String> seenChunkIds = new HashSet<>();

        int currentLength = 0;

        for (RerankedChunk chunk : rankedChunks) {

            // Prevent duplicate chunk inclusion.
            if (!seenChunkIds.add(chunk.chunkId())) {
                continue;
            }

            int requiredLength =
                    chunk.content().length();

            if (currentLength + requiredLength >
                    maximumCharacters) {

                continue;
            }

            selected.add(chunk);

            currentLength += requiredLength;
        }

        return List.copyOf(selected);
    }
}