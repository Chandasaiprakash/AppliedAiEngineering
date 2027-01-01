package com.example.ai.agent.controller;

import com.example.ai.agent.service.BankingAgentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/agents/banking")
@RequiredArgsConstructor
public class BankingAgentController {
    private final BankingAgentService agent;

    @PostMapping("/ask")
    public AgentResponse ask(@Valid @RequestBody AgentRequest request) {
        return new AgentResponse(agent.ask(request.question()));
    }

    public record AgentRequest(@NotBlank @Size(max = 1000) String question) {}
    public record AgentResponse(String answer) {}
}
