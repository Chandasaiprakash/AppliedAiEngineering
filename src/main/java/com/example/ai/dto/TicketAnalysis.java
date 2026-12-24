package com.example.ai.dto;

public record TicketAnalysis(

        String category,

        String priority,

        String summary,

        String recommendedAction

) {}