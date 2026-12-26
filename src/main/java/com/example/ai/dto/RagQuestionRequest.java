package com.example.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RagQuestionRequest(

        @NotBlank(message = "Question cannot be empty")
        @Size(max = 2000)
        String question

) {}