package com.example.ai.agent.dto;

import java.math.BigDecimal;

public record AccountBalanceResponse(String accountId, BigDecimal availableBalance,
                                     String currency, String status) {}
