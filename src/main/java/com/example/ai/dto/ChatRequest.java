package com.example.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(

        @NotBlank(message = "Message cannot be empty")
        @Size(max = 4000,
                message = "Message must not exceed 4000 characters")
        String message

) {}