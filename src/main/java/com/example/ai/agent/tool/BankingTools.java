package com.example.ai.agent.tool;

import com.example.ai.agent.dto.AccountBalanceResponse;
import com.example.ai.agent.dto.ComplaintResponse;
import com.example.ai.agent.dto.TransactionResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** Day 16 fixtures shared by all demo users. No real accounts or payment operations. */
@Slf4j
@Component
public class BankingTools {

    @Tool(name = "get_transaction_status",
          description = "Look up a payment's status, amount and reversal status by transaction ID. Read only.")
    public TransactionResponse getTransactionStatus(
            @ToolParam(description = "User-supplied TXN followed by 4 to 12 digits") String transactionId) {
        log.info("Executing get_transaction_status");
        log.info("Received transactionId: [{}]", transactionId);
        if (transactionId == null || !transactionId.matches("TXN[0-9]{4,12}")) {
            return new TransactionResponse(null, null, null, "INVALID_TRANSACTION_ID", null);
        }
        return switch (transactionId) {
            case "TXN1001" -> new TransactionResponse(transactionId, new BigDecimal("5000.00"),
                    "INR", "FAILED", "PENDING");
            case "TXN1002" -> new TransactionResponse(transactionId, new BigDecimal("2500.00"),
                    "INR", "SUCCESS", "NOT_APPLICABLE");
            case "TXN1003" -> new TransactionResponse(transactionId, new BigDecimal("10000.00"),
                    "INR", "PENDING", "NOT_INITIATED");
            default -> new TransactionResponse(transactionId, null, null, "NOT_FOUND", null);
        };
    }

    @Tool(name = "get_complaint_status",
          description = "Look up an existing support complaint by complaint ID. Cannot create or change tickets.")
    public ComplaintResponse getComplaintStatus(
            @ToolParam(description = "User-supplied CMP followed by 4 to 12 digits") String complaintId) {
        log.info("Executing get_complaint_status");
        if (complaintId == null || !complaintId.matches("CMP[0-9]{4,12}")) {
            return new ComplaintResponse(null, null, "INVALID_COMPLAINT_ID", null);
        }
        return switch (complaintId) {
            case "CMP1001" -> new ComplaintResponse(complaintId, "TXN1001", "OPEN", "Payment reversal pending");
            case "CMP1002" -> new ComplaintResponse(complaintId, "TXN1002", "RESOLVED", "Payment completed");
            default -> new ComplaintResponse(complaintId, null, "NOT_FOUND", null);
        };
    }

    @Tool(name = "get_account_balance",
          description = "Look up available balance and currency by account ID. Cannot move money.")
    public AccountBalanceResponse getAccountBalance(
            @ToolParam(description = "User-supplied ACC followed by 4 to 12 digits") String accountId) {
        log.info("Executing get_account_balance");
        if (accountId == null || !accountId.matches("ACC[0-9]{4,12}")) {
            return new AccountBalanceResponse(null, null, null, "INVALID_ACCOUNT_ID");
        }
        return switch (accountId) {
            case "ACC1001" -> new AccountBalanceResponse(accountId, new BigDecimal("12500.00"), "INR", "FOUND");
            case "ACC1002" -> new AccountBalanceResponse(accountId, new BigDecimal("0.00"), "INR", "FOUND");
            default -> new AccountBalanceResponse(accountId, null, null, "NOT_FOUND");
        };
    }
}
