package com.example.ai.agent;

import com.example.ai.agent.service.BankingAgentService;
import com.example.ai.agent.tool.BankingTools;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

class BankingAgentServiceTest {
    @Test
    void chatClientExecutesRealCallbackAndReturnsObservationToModel() {
        var calls = new AtomicInteger();
        ChatModel model = prompt -> {
            if (calls.incrementAndGet() == 1) {
                var request = new AssistantMessage.ToolCall("call-1", "function", "get_transaction_status",
                        "{\"transactionId\":\"TXN1001\"}");
                var result = response(AssistantMessage.builder().content("").toolCalls(List.of(request)).build());
                assertThat(result.hasToolCalls()).isTrue();
                return result;
            }
            var observation = (ToolResponseMessage) prompt.getInstructions().getLast();
            assertThat(observation.getResponses().getFirst().responseData())
                    .contains("FAILED", "PENDING", "TXN1001");
            return response(new AssistantMessage("Demo reversal pending."));
        };
        var agent = agentWith(model);
        assertThat(agent.ask("Check TXN1001")).isEqualTo("Demo reversal pending.");
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void emptyFinalMessageIsBadGateway() {
        ChatModel model = prompt -> response(new AssistantMessage(" "));
        var agent = agentWith(model);
        assertThatThrownBy(() -> agent.ask("Hello")).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("502");
    }

    private BankingAgentService agentWith(ChatModel model) {
        var builder = ChatClient.builder(new ChatModel() {
            @Override public OllamaChatOptions getOptions() { return OllamaChatOptions.builder().build(); }
            @Override public OllamaChatOptions getDefaultOptions() { return getOptions(); }
            @Override public ChatResponse call(Prompt prompt) {
                assertThat(prompt.getOptions()).isInstanceOf(OllamaChatOptions.class);
                return model.call(prompt);
            }
        });
        return new BankingAgentService(builder, new BankingTools());
    }

    private ChatResponse response(AssistantMessage message) {
        return new ChatResponse(List.of(new Generation(message)));
    }
}
