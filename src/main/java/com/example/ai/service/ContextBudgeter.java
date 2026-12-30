package com.example.ai.service;

import org.springframework.ai.document.Document;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

@Component
public class ContextBudgeter {

    public List<Document> select(
            List<Document> rankedChunks,
            int maximumCharacters) {

        if (maximumCharacters <= 0) {
            throw new IllegalArgumentException(
                    "Context budget must be positive"
            );
        }

        List<Document> selected = new ArrayList<>();

        Set<String> seenChunkIds = new HashSet<>();

        int currentLength = 0;

        for (Document chunk : rankedChunks) {

            // Prevent duplicate chunk inclusion.
            if (!seenChunkIds.add(chunk.getId())) {
                continue;
            }

            int requiredLength =
                    chunk.getText().length() + 12;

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