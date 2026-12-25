package com.example.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KnowledgeSearchRequest(

        @NotBlank(message = "Question cannot be empty")
        @Size(max = 2000, message = "Question is too long")
        String query

) {}