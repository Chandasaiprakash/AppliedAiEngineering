package com.example.ai.service;

import com.example.ai.gateway.OllamaChatGateway;
import com.example.ai.security.UserContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.document.Document;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class RagServiceTest {
    private final UserContext user = new UserContext("u", "A", "PAYMENTS", Set.of("SCOPE_rag.read"));
    private final RetrievalStrategy search = mock(RetrievalStrategy.class);
    private final OllamaChatGateway gateway = mock(OllamaChatGateway.class);
    private final RagService rag = new RagService(search, gateway, new ContextBudgeter(), 5, 40);

    private void stub(String answer) {
        when(search.retrieve(user, "deadline?", 5)).thenReturn(List.of(
                new Document("one", "Five days", Map.of("source", "policy.pdf")),
                new Document("two", "x".repeat(50), Map.of("source", "other.pdf"))));
        when(gateway.grounded(anyString(), anyString())).thenReturn(
                new ChatResponse(List.of(new Generation(new AssistantMessage(answer)))));
    }

    @Test void emptyRetrievalSkipsInference() {
        assertThat(rag.ask(user, "deadline?").abstained()).isTrue();
        verifyNoInteractions(gateway);
    }

    @Test void citesOnlyIncludedEvidence() {
        stub("Five days [S1]");
        var result = rag.ask(user, "deadline?");
        assertThat(result.citationSources()).containsExactly(entry("S1", "policy.pdf"));
        assertThat(result.retrievedDocuments()).hasSize(2);
        assertThat(result.evidence()).hasSize(1);
    }

    @Test void acceptsExplicitAbstention() {
        stub("INSUFFICIENT_EVIDENCE");
        assertThat(rag.ask(user, "deadline?").abstained()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Five days", "Five days [S2]", "Five days [S1] [S9]", " "})
    void rejectsBadGeneration(String reply) {
        stub(reply);
        assertThatThrownBy(() -> rag.ask(user, "deadline?"))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("502");
    }
}
