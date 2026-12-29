package com.example.ai.evaluation;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.evaluation.RelevancyEvaluator;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Tag("llm-eval")
class RagRelevancyIntegrationTest {

    @Autowired
    private final RagEvaluationService ragRunner;
    private final RelevancyEvaluator evaluator;

    @Autowired
    RagRelevancyIntegrationTest(
            RagEvaluationService ragRunner,
            ChatModel chatModel
    ) {
        this.ragRunner = ragRunner;

        this.evaluator = new RelevancyEvaluator(
                ChatClient.builder(chatModel)
        );
    }

    @Test
    void generatedAnswerShouldBeRelevantToRetrievedContext() {

        String question =
                "What happens when a domestic transfer fails?";

        RagEvaluationService.EvaluationReport result = ragRunner.evaluate(
                "local-dev",
                question,
                false
        );

        EvaluationRequest request = new EvaluationRequest(
                question,
                result.retrievedDocuments(),
                result.answer()
        );

        var evaluation = evaluator.evaluate(request);

        assertThat(evaluation.isPass())
                .as("Answer should be relevant to the question and context")
                .isTrue();
    }
}