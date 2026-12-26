package com.example.ai.dto;

import java.util.List;

public record RagAnswerResponse(

        String answer,

        boolean abstained,

        List<RagSource> sources

) {}