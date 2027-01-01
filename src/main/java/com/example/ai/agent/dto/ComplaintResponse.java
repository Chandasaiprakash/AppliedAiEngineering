package com.example.ai.agent.dto;

public record ComplaintResponse(String complaintId, String transactionId,
                                String status, String description) {}
