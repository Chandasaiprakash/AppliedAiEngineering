package com.example.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TicketRequest(

        @NotBlank(message = "Ticket cannot be empty")
        @Size(max = 2000, message = "Ticket is too long")
        String description

) {}