package com.example.ai.agent;

import com.example.ai.agent.security.ToolAuthorizationService;
import com.example.ai.agent.service.EnterpriseAgentService;
import com.example.ai.agent.tool.*;
import com.example.ai.dto.DocumentIngestionResponse;
import com.example.ai.security.CurrentUserService;
import com.example.ai.security.UserContext;
import com.example.ai.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class EnterpriseAgentTest {
    private final RetrievalStrategy search = mock(RetrievalStrategy.class);
    private final IngestionJobs jobs = mock(IngestionJobs.class);
    private final CurrentUserService users = mock(CurrentUserService.class);
    private final ToolAuthorizationService auth = new ToolAuthorizationService();
    private final KnowledgeTools knowledge = new KnowledgeTools(search, new ContextBudgeter(), auth);
    private final DocumentTools documents = new DocumentTools(jobs, auth);
    private final UserContext user = new UserContext("u", "tenant-A", "PAYMENTS",
            Set.of("SCOPE_rag.read", "SCOPE_ai.use"));
    private final UUID id = UUID.randomUUID();

    private ToolContext context() {
        return new ToolContext(Map.of(ToolAuthorizationService.USER_CONTEXT, user,
                AgentRequestContext.KEY, new AgentRequestContext("Status of " + id)));
    }

    @Test void modelCannotSupplyIdentity() {
        var tools = ToolCallbacks.from(knowledge, documents);
        assertThat(tools).hasSize(2);
        for (var tool : tools) {
            assertThat(tool.getToolDefinition().inputSchema())
                    .doesNotContain("tenantId", "userContext", "department", "agentRequest", "authorities");
        }
    }

    @Test void rejectsMissingOrUnauthorizedContext() {
        var forbidden = new UserContext("u", "tenant-A", "PAYMENTS", Set.of("SCOPE_ai.use"));
        var ctx = new ToolContext(Map.of(ToolAuthorizationService.USER_CONTEXT, forbidden));
        assertThatThrownBy(() -> knowledge.searchKnowledgeBase("policy",ctx))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> documents.getDocumentStatus(id.toString(),null))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(search,jobs);
    }

    @Test void inventedOrInvalidJobIdsNeverReachPostgres() {
        assertThat(documents.getDocumentStatus(UUID.randomUUID().toString(),context()).status())
                .isEqualTo("INVALID_JOB_ID");
        assertThat(documents.getDocumentStatus("bad",context()).status()).isEqualTo("INVALID_JOB_ID");
        verifyNoInteractions(jobs);
    }

    @Test void inaccessibleJobsHaveNoMetadata() {
        when(jobs.status(id,user)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));
        var result = documents.getDocumentStatus(id.toString(),context());
        assertThat(result.status()).isEqualTo("NOT_FOUND");
        assertThat(result.fileName()).isNull();
    }

    @Test void jobStatusComesFromPostgresEvenIfModelContradictsIt() {
        when(jobs.status(id,user)).thenReturn(new DocumentIngestionResponse(id,"doc","policy.pdf","PROCESSING",1,0));
        var result = agent("get_document_ingestion_status","{\"jobId\":\"" + id + "\"}",
                "PROCESSING","The job is complete.").ask("Check " + id);
        assertThat(result.job().status()).isEqualTo("PROCESSING");
        assertThat(result.answer()).contains("PROCESSING").doesNotContain("complete");
        verify(jobs).status(id,user);
    }

    @Test void searchUsesOnlyBudgetedEvidenceAndVerifiedScope() {
        when(search.retrieve(user,"reversal",5,RetrievalStrategy.Mode.RERANKED)).thenReturn(List.of(
                new Document("a","Five days",Map.of("source","policy.pdf","page_number",4)),
                new Document("b","x".repeat(3000),Map.of("source","oversize.pdf"))));
        var result = policyAgent("Five days","Five days [S1]").ask("Reversal deadline?");
        assertThat(result.sources()).containsExactly(entry("S1","policy.pdf (p. 4)"));
        assertThat(result.answer()).isEqualTo("Five days [S1]");
        verify(search).retrieve(user,"reversal",5,RetrievalStrategy.Mode.RERANKED);
    }

    @ParameterizedTest
    @ValueSource(strings={"Five days [S9]", "Five days"})
    void rejectsBadCitations(String text) {
        when(search.retrieve(user,"reversal",5,RetrievalStrategy.Mode.RERANKED))
                .thenReturn(List.of(new Document("Five days")));
        assertThatThrownBy(() -> policyAgent("Five days",text).ask("Reversal?"))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("502");
    }

    @Test void emptySearchCannotProduceInventedPolicy() {
        assertThat(policyAgent("NO_EVIDENCE","Five days [S1]").ask("Reversal?").answer())
                .contains("Insufficient evidence");
    }

    private EnterpriseAgentService policyAgent(String observation, String answer) {
        return agent("search_knowledge_base","{\"query\":\"reversal\"}",observation,answer);
    }

    private EnterpriseAgentService agent(String tool, String arguments, String expected, String reply) {
        when(users.getCurrentUser()).thenReturn(user);
        ChatModel scripted = new ChatModel() {
            int calls;
            @Override public OllamaChatOptions getOptions() { return OllamaChatOptions.builder().build(); }
            @Override public OllamaChatOptions getDefaultOptions() { return getOptions(); }
            @Override public ChatResponse call(Prompt prompt) {
                if (++calls == 1) {
                    var call = new AssistantMessage.ToolCall("1","function",tool,arguments);
                    return response(AssistantMessage.builder().content("").toolCalls(List.of(call)).build());
                }
                assertThat(calls).isEqualTo(2);
                var observation = (ToolResponseMessage) prompt.getInstructions().getLast();
                assertThat(observation.getResponses().getFirst().responseData()).contains(expected);
                return response(new AssistantMessage(reply));
            }
            private ChatResponse response(AssistantMessage message) {
                return new ChatResponse(List.of(new Generation(message)));
            }
        };
        return new EnterpriseAgentService(ChatClient.builder(scripted),users,knowledge,documents);
    }
}
