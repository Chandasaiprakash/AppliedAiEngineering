package com.example.ai.agent;

import com.example.ai.agent.security.ToolAuthorizationService;
import com.example.ai.agent.service.ControlledAgentService;
import com.example.ai.agent.tool.DocumentTools;
import com.example.ai.agent.tool.KnowledgeTools;
import com.example.ai.dto.DocumentIngestionResponse;
import com.example.ai.security.CurrentUserService;
import com.example.ai.security.UserContext;
import com.example.ai.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.prompt.Prompt;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

import static com.example.ai.agent.service.ControlledAgentService.Outcome.*;
import static com.example.ai.service.RetrievalStrategy.Mode.RERANKED;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ControlledAgentTest {
    private final UserContext user = new UserContext("reader","local-dev","PAYMENTS",Set.of("SCOPE_rag.read","SCOPE_ai.use"));
    private final UUID job = UUID.fromString("c4b68391-aadf-4c53-a730-36d68b722db1");
    private final String query = "ATM reversal policy";
    private final String both = "Check ingestion job " + job + " and find the ATM reversal policy.";
    private final ChatModel model = mock(ChatModel.class);
    private final IngestionJobs jobs = mock(IngestionJobs.class);
    private final RetrievalStrategy search = mock(RetrievalStrategy.class);
    private ControlledAgentService agent;

    @BeforeEach void setup() {
        var auth = new ToolAuthorizationService();
        var users = mock(CurrentUserService.class);
        when(users.getCurrentUser()).thenReturn(user);
        agent = new ControlledAgentService(users, new DocumentTools(jobs, auth),
                new KnowledgeTools(search,new ContextBudgeter(),auth), model);
        status("COMPLETED");
        when(search.retrieve(user,query,5,RERANKED)).thenReturn(List.of(
                new Document("a","Example reversal period: five days.",Map.of("source","atm.pdf","page_number",13))));
    }

    private void status(String status) {
        when(jobs.status(job,user)).thenReturn(new DocumentIngestionResponse(job,"d","Credit-Card-Policy.pdf",status,1,84));
    }

    @Test void combinedRequestUsesOneModelCallForSynthesisOnly() {
        when(model.call(any(Prompt.class))).thenReturn(text("Five days [S1]"));
        var r = agent.ask(both);
        assertThat(r.outcome()).isEqualTo(COMPLETED);
        assertThat(r.answer()).contains("84","Five days [S1]");
        assertThat(r.sources()).containsEntry("S1","atm.pdf (p. 13)");
        assertThat(r.steps()).containsExactly("JOB_COMPLETED","POLICY_FOUND","CITATIONS_VALID");
        var prompt = ArgumentCaptor.forClass(Prompt.class);
        var order = inOrder(jobs, search, model);
        order.verify(jobs).status(job, user);
        order.verify(search).retrieve(user, query, 5, RERANKED);
        order.verify(model).call(prompt.capture());
        verifyNoMoreInteractions(jobs, search, model);
        assertThat(prompt.getValue().getInstructions().getLast().getText())
                .containsOnlyOnce("[S1]").contains(query, "Example reversal period")
                .doesNotContain(job.toString(), "Credit-Card-Policy.pdf");
    }

    @Test void independentPendingJobStillSearchesWithoutOrderingCall() {
        status("PROCESSING");
        when(model.call(any(Prompt.class))).thenReturn(text("Five days [S1]"));
        var r = agent.ask(both);
        assertThat(r.steps()).containsExactly("JOB_PROCESSING", "POLICY_FOUND", "CITATIONS_VALID");
        verify(model).call(any(Prompt.class));
        verify(search).retrieve(user, query, 5, RERANKED);
    }

    @Test void combinedRequestWithoutEvidenceUsesNoModel() {
        var r = agent.ask("Check job " + job + " and find the refund policy.");
        assertThat(r.job().chunkCount()).isEqualTo(84);
        assertThat(r.outcome()).isEqualTo(NO_EVIDENCE);
        verifyNoInteractions(model);
    }

    @Test void citationRepairDoesNotRepeatLookups() {
        when(model.call(any(Prompt.class))).thenReturn(text("Five days"), text("Five days [S1]"));
        var r = agent.ask(both);
        assertThat(r.steps()).containsExactly("JOB_COMPLETED","POLICY_FOUND","DRAFT_REJECTED","CITATIONS_VALID");
        verify(search).retrieve(user,query,5,RERANKED);
        verify(jobs).status(job,user);
        verify(model,times(2)).call(any(Prompt.class));
        verifyNoMoreInteractions(search,jobs,model);
    }

    @Test void twoBadDraftsStopAndKeepVerifiedJob() {
        when(model.call(any(Prompt.class))).thenReturn(text("wrong [S8]"),text("uncited claim"));
        var r = agent.ask(both);
        assertThat(r.outcome()).isEqualTo(UNVERIFIED);
        assertThat(r.answer()).contains("84").doesNotContain("wrong","uncited claim");
        verify(model,times(2)).call(any(Prompt.class));
        verify(search).retrieve(user,query,5,RERANKED);
    }

    @Test void conditionalPendingStopsBeforeSearch() {
        status("PROCESSING");
        var r = agent.ask("Check job " + job + " and if completed, find the ATM reversal policy.");
        assertThat(r.outcome()).isEqualTo(CONDITION_NOT_MET);
        verifyNoInteractions(search,model);
    }

    @Test void completedConditionEnablesRetrieval() {
        when(model.call(any(Prompt.class))).thenReturn(text("Five days [S1]"));
        var r = agent.ask("Check job " + job + " and if completed, find the ATM reversal policy.");
        assertThat(r.outcome()).isEqualTo(COMPLETED);
        verify(model).call(any(Prompt.class));
        assertThat(r.steps()).containsExactly("JOB_COMPLETED","POLICY_FOUND","CITATIONS_VALID");
    }

    @Test void inaccessibleJobDoesNotBlockIndependentPolicy() {
        when(jobs.status(job,user)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));
        when(model.call(any(Prompt.class))).thenReturn(text("Five days [S1]"));
        var r = agent.ask(both);
        assertThat(r.outcome()).isEqualTo(PARTIAL);
        assertThat(r.answer()).contains("No accessible job","Five days").doesNotContain("Credit-Card");
    }

    @Test void statusOnlyUsesNoModel() {
        assertThat(agent.ask("Check job " + job).job().chunkCount()).isEqualTo(84);
        verifyNoInteractions(model,search);
    }

    @Test void missingIdAsksForInput() {
        assertThat(agent.ask("Has my document been processed?").outcome()).isEqualTo(NEEDS_INPUT);
        verifyNoInteractions(model,search,jobs);
    }

    @Test void noEvidenceSkipsGeneration() {
        assertThat(agent.ask("What is the refund policy?").outcome()).isEqualTo(NO_EVIDENCE);
        verifyNoInteractions(model,jobs);
    }

    @Test void explicitAbstentionNeverRetried() {
        when(model.call(any(Prompt.class))).thenReturn(text("INSUFFICIENT_EVIDENCE"));
        assertThat(agent.ask(query).steps()).containsExactly("POLICY_FOUND","ABSTAINED");
        verify(model).call(any(Prompt.class));
    }

    private ChatResponse text(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }
}
