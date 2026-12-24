package com.example.ai.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;


@Service
@Slf4j
public class AiChatService {

    private final ChatClient chatClient;

    public AiChatService(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    public String generateResponse(String message) {

        ChatResponse response = chatClient.prompt()
                .user(message)
                .call()
                .chatResponse();

        var generation = response.getResult();
        var output = generation.getOutput();
        var metadata = generation.getMetadata();

        String content = output.getText();

        int reasoningParts = output.getReasoning().size();

        log.info("Final content length: {}",
                content == null ? 0 : content.length());

        log.info("Reasoning parts: {}", reasoningParts);

        log.info("Finish reason: {}",
                metadata.getFinishReason());

        log.info("Finish category: {}",
                metadata.getFinishReasonCategory());

        if (content == null || content.isBlank()) {
            throw new IllegalStateException(
                    "LLM returned no final response. Finish reason: "
                            + metadata.getFinishReason()
            );
        }

        return content;
    }
}