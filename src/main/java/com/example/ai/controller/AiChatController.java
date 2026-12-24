package com.example.ai.controller;

import com.example.ai.dto.ChatRequest;
import com.example.ai.dto.ChatReply;
import com.example.ai.service.AiChatService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ai")
public class AiChatController {

    private final AiChatService aiChatService;

    public AiChatController(
            AiChatService aiChatService) {

        this.aiChatService = aiChatService;
    }

    @PostMapping("/chat")
    public ChatReply chat(
            @Valid @RequestBody ChatRequest request) {

        String answer = aiChatService.generateResponse(
                request.message()
        );

        return new ChatReply(answer);
    }
}