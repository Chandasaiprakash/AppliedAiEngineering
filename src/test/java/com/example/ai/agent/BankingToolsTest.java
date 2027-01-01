package com.example.ai.agent;

import com.example.ai.agent.tool.BankingTools;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class BankingToolsTest {
    private final ToolCallback[] callbacks = ToolCallbacks.from(new BankingTools());
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void exposesOnlyTheThreeDemoLookups() {
        assertThat(callbacks).extracting(c -> c.getToolDefinition().name())
                .containsExactlyInAnyOrder("get_transaction_status", "get_complaint_status", "get_account_balance");
        for (var callback : callbacks) {
            var definition = callback.getToolDefinition();
            System.out.println(definition.name() + " " + definition.inputSchema());
            assertThat(definition.description()).isNotBlank();
        }
    }

    @ParameterizedTest
    @CsvSource({
            "get_transaction_status,transactionId,TXN1001,transactionStatus,FAILED",
            "get_transaction_status,transactionId,TXN1002,transactionStatus,SUCCESS",
            "get_transaction_status,transactionId,TXN1003,transactionStatus,PENDING",
            "get_transaction_status,transactionId,TXN9999,transactionStatus,NOT_FOUND",
            "get_transaction_status,transactionId,ACC1001,transactionStatus,INVALID_TRANSACTION_ID",
            "get_complaint_status,complaintId,CMP1001,status,OPEN",
            "get_complaint_status,complaintId,CMP1002,status,RESOLVED",
            "get_complaint_status,complaintId,CMP9999,status,NOT_FOUND",
            "get_complaint_status,complaintId,TXN1001,status,INVALID_COMPLAINT_ID",
            "get_account_balance,accountId,ACC1001,status,FOUND",
            "get_account_balance,accountId,ACC9999,status,NOT_FOUND",
            "get_account_balance,accountId,CMP1001,status,INVALID_ACCOUNT_ID"
    })
    void invokesCallbackUsingGeneratedParameterName(String name, String key, String id,
                                                    String field, String expected) {
        var callback = Arrays.stream(callbacks)
                .filter(c -> c.getToolDefinition().name().equals(name)).findFirst().orElseThrow();
        var schema = json.readTree(callback.getToolDefinition().inputSchema());
        assertThat(schema.path("properties").has(key)).isTrue();
        assertThat(schema.path("required").get(0).asString()).isEqualTo(key);
        String arguments = json.writeValueAsString(java.util.Map.of(key, id));
        assertThat(json.readTree(callback.call(arguments)).path(field).asString()).isEqualTo(expected);
    }

    @Test
    void distinguishesZeroBalanceFromMissingAccount() {
        var tools = new BankingTools();
        assertThat(tools.getAccountBalance("ACC1002").availableBalance()).isZero();
        assertThat(tools.getAccountBalance("ACC9999").availableBalance()).isNull();
    }
}
