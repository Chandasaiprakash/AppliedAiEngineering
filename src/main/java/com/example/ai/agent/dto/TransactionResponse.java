package com.example.ai.agent.dto;

import java.math.BigDecimal;

public record TransactionResponse(String transactionId, BigDecimal amount, String currency,
                                  String transactionStatus, String reversalStatus) {}
