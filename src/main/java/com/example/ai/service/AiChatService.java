package com.example.ai.service;

import com.example.ai.gateway.OllamaChatGateway;

import lombok.RequiredArgsConstructor;

import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AiChatService {

    private final OllamaChatGateway gateway;

    public String generate(String prompt) {

        ChatResponse response = gateway.generate(prompt);

        if (response == null || response.getResult() == null) {
            throw new IllegalStateException(
                    "Model returned no generation"
            );
        }

        var generation = response.getResult();

        var metadata = generation.getMetadata();

        if (metadata.getFinishReasonCategory()
                == FinishReasonCategory.TRUNCATED) {

            throw new IllegalStateException(
                    "Model response was truncated"
            );
        }

        String answer = generation.getOutput().getText();

        if (answer == null || answer.isBlank()) {
            throw new IllegalStateException(
                    "Model returned empty content"
            );
        }

        return answer;
    }
}