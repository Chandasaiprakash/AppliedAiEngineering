package com.example.ai.service;

import com.example.ai.security.UserContext;
import org.springframework.ai.document.Document;

import java.util.List;

public interface RetrievalStrategy {

    List<Document> retrieve(
            UserContext user,
            String question,
            int topK
    );
}
