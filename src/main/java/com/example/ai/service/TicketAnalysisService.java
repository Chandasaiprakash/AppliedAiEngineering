package com.example.ai.service;

import com.example.ai.dto.TicketAnalysis;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
public class TicketAnalysisService {

    private final ChatClient chatClient;

    @Value("classpath:/prompts/v1/ticket-system.st")
    private Resource systemPromptResource;

    @Value("classpath:/prompts/v1/ticket-user.st")
    private Resource userPromptResource;

    public TicketAnalysisService(
            ChatClient.Builder builder) {

        this.chatClient = builder.build();
    }

    public TicketAnalysis analyze(String description) {

        return chatClient.prompt()

                .system(s -> s.text(systemPromptResource))
                .user(u -> u.text(userPromptResource)
                        .param("description", description))
                .call()
                .entity(TicketAnalysis.class);
    }
}