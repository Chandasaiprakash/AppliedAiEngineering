package com.example.ai.gateway;

import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;

import lombok.RequiredArgsConstructor;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;

@Component
public class OllamaChatGateway {

    private final ChatClient chatClient;

    public OllamaChatGateway(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    @Retry(name = "ollama")
    @CircuitBreaker(name = "ollama")
    @RateLimiter(name = "ollama")
    @Bulkhead(
            name = "ollama",
            type = Bulkhead.Type.SEMAPHORE
    )
    public ChatResponse generate(String prompt) {

        return chatClient.prompt()
                .messages(new org.springframework.ai.chat.messages.UserMessage(prompt))
                .call()
                .chatResponse();
    }
    @Retry(name = "ollama")
    @CircuitBreaker(name = "ollama")
    @RateLimiter(name = "ollama")
    @Bulkhead(
            name = "ollama",
            type = Bulkhead.Type.SEMAPHORE
    )
    public ChatResponse grounded(String system, String prompt) {
        return chatClient.prompt().system(system).messages(new org.springframework.ai.chat.messages.UserMessage(prompt)).call().chatResponse();
    }
}
