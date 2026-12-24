package com.example.ai.service;

import com.example.ai.dto.TicketAnalysis;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
public class TicketAnalysisService {

    private final ChatClient chatClient;
    private final Validator validator;

    @Value("classpath:/prompts/v1/ticket-system.st")
    private Resource systemPromptResource;

    @Value("classpath:/prompts/v1/ticket-user.st")
    private Resource userPromptResource;

    public TicketAnalysisService(
            ChatClient.Builder builder, Validator validator) {

        this.chatClient = builder.build();
        this.validator = validator;
    }

    public TicketAnalysis analyze(String description) {

        TicketAnalysis result= chatClient.prompt()
                .system(s -> s.text(systemPromptResource))
                .user(u -> u.text(userPromptResource)
                        .param("description", description))
                .call()
                .entity(
        TicketAnalysis.class,
                spec -> spec
                        .useProviderStructuredOutput()
                        .validateSchema()
                );

        validateBusinessOutput(result);

        return result;
    }

    private void validateBusinessOutput(
            TicketAnalysis result) {

        Set<ConstraintViolation<TicketAnalysis>> violations =
                validator.validate(result);

        if (!violations.isEmpty()) {

            String errors = violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .reduce((a, b) -> a + "; " + b)
                    .orElse("Invalid AI response");

            throw new IllegalStateException(
                    "AI output validation failed: " + errors
            );
        }
    }
}