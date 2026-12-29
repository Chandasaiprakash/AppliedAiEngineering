package com.example.ai.evaluation;

import com.example.ai.security.UserContext;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Tag("llm-eval")
class RagRelevancyIntegrationTest {
    @Autowired RagEvaluationService evaluator;

    @Test
    void generatedAnswerShouldBeRelevantToRetrievedContext() {
        var user = new UserContext("test", "local-dev", "PAYMENTS", Set.of("SCOPE_rag.read"));
        var report = evaluator.evaluate(user, "What happens when a domestic transfer fails?", false);
        assertThat(report.passed()).isTrue();
    }
}
