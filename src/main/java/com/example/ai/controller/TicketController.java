package com.example.ai.controller;

import com.example.ai.dto.TicketRequest;
import com.example.ai.dto.TicketAnalysis;
import com.example.ai.service.TicketAnalysisService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tickets")
public class TicketController {

    private final TicketAnalysisService ticketService;

    public TicketController(
            TicketAnalysisService ticketService) {

        this.ticketService = ticketService;
    }

    @PostMapping("/analyze")
    public TicketAnalysis analyze(
            @Valid @RequestBody TicketRequest request) {

        return ticketService.analyze(
                request.description()
        );
    }
}