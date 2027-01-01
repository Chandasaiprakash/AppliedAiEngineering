package com.example.ai.agent.controller;

import com.example.ai.agent.service.EnterpriseAgentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/agents")
@RequiredArgsConstructor
public class EnterpriseAgentController {
    private final EnterpriseAgentService agent;

    @PostMapping("/ask")
    @PreAuthorize("hasAuthority('SCOPE_ai.use') and hasAuthority('SCOPE_rag.read')")
    public EnterpriseAgentService.Answer ask(@Valid @RequestBody AgentRequest request) {
        return agent.ask(request.question());
    }

    public record AgentRequest(@NotBlank @Size(max = 1000) String question) {}
}
