package com.example.ai.service;

import com.example.ai.dto.RagSource;

import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class RetrievedContext {

    public String build(List<Document> documents) {

        StringBuilder context = new StringBuilder();

        for (int i = 0; i < documents.size(); i++) {

            Document document = documents.get(i);

            Map<String, Object> metadata =
                    document.getMetadata();

            String reference = "S" + (i + 1);

            context.append("[")
                    .append(reference)
                    .append("]\n");

            context.append("Source: ")
                    .append(metadata.getOrDefault(
                            "source", "Unknown"
                    ))
                    .append("\n");

            context.append("Page: ")
                    .append(metadata.getOrDefault(
                            "page_number", "Unknown"
                    ))
                    .append("\n");

            context.append("Evidence:\n")
                    .append(document.getText())
                    .append("\n\n");
        }

        return context.toString();
    }

    public List<RagSource> extractSources(
            List<Document> documents) {

        List<RagSource> sources = new ArrayList<>();

        for (int i = 0; i < documents.size(); i++) {

            Document document = documents.get(i);

            Map<String, Object> metadata =
                    document.getMetadata();

            sources.add(
                    new RagSource(
                            "S" + (i + 1),
                            value(metadata, "source"),
                            value(metadata, "page_number"),
                            document.getId(),
                            document.getScore()
                    )
            );
        }

        return List.copyOf(sources);
    }

    private String value(
            Map<String, Object> metadata,
            String key) {

        Object value = metadata.get(key);

        return value == null
                ? null
                : value.toString();
    }
}