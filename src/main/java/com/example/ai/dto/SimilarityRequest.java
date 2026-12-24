package com.example.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SimilarityRequest(

        @NotBlank
        @Size(max = 2000)
        String textA,

        @NotBlank
        @Size(max = 2000)
        String textB

) {}