package com.example.ai.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import reactor.core.publisher.Flux;

@Service
public class AiStreamingService {

    private final ChatClient chatClient;

    public AiStreamingService(
            ChatClient.Builder builder) {

        this.chatClient = builder.build();
    }

    public Flux<String> streamResponse(String message) {

        return chatClient.prompt()

                .system("""
                    You are a technical assistant
                    specializing in Java and distributed systems.

                    Provide accurate, clear explanations.
                    Use practical examples where appropriate.
                    """)

                .user(message)

                .stream()

                .content();
    }
}