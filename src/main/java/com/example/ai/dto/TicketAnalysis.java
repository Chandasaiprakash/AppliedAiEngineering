package com.example.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record TicketAnalysis(

        @NotNull
        TicketCategory category,

        @NotNull
        TicketPriority priority,

        @NotBlank
        String summary,

        @NotBlank
        String recommendedAction

) {}