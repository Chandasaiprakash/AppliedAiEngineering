package com.example.ai.evaluation;

import com.example.ai.security.UserContext;
import com.example.ai.service.RagService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.evaluation.RelevancyEvaluator;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RagEvaluationService {

    private final RagService ragService;
    private final RelevancyEvaluator relevancyEvaluator;
    private final CitationValidator citationValidator;

    public RagEvaluationService(
            RagService ragService,
            ChatModel judgeChatModel
    ) {
        this.ragService = ragService;

        /*
         * For learning, the configured local ChatModel is used as the judge.
         * In a serious evaluation environment, use a separately configured
         * and independently validated judge model.
         */
        this.relevancyEvaluator = new RelevancyEvaluator(
                ChatClient.builder(judgeChatModel)
        );

        this.citationValidator = new CitationValidator();
    }

    public EvaluationReport evaluate(
            UserContext user,
            String question,
            boolean expectedAbstention
    ) {

        RagService.RagResult ragResult =
                ragService.ask(user, question);

        boolean actualAbstention = ragResult.abstained();

        boolean abstentionCorrect =
                actualAbstention == expectedAbstention;

        boolean relevanceEvaluated = !actualAbstention;
        boolean answerRelevant = false;

        /*
         * Do not ask the judge to evaluate an answer that intentionally
         * abstained because there was no usable retrieval context.
         */
        if (relevanceEvaluated) {

            EvaluationRequest evaluationRequest =
                    new EvaluationRequest(
                            question,
                            ragResult.retrievedDocuments(),
                            ragResult.answer()
                    );

            answerRelevant = relevancyEvaluator
                    .evaluate(evaluationRequest)
                    .isPass();
        }

        boolean citationsValid =
                citationValidator.hasOnlyValidCitations(
                        ragResult.answer(),
                        ragResult.validCitationIds()
                );

        boolean passed =
                abstentionCorrect
                        && citationsValid
                        && (actualAbstention || answerRelevant);

        List<SourceReference> sources =
                ragResult.citationSources()
                        .entrySet()
                        .stream()
                        .map(entry -> new SourceReference(
                                entry.getKey(),
                                entry.getValue()
                        ))
                        .toList();

        return new EvaluationReport(
                question,
                ragResult.answer(),
                ragResult.retrievedDocuments().size(),
                ragResult.retrievedDocuments(),
                expectedAbstention,
                actualAbstention,
                abstentionCorrect,
                relevanceEvaluated,
                answerRelevant,
                citationsValid,
                passed,
                sources
        );
    }

    public record EvaluationReport(
            String question,
            String answer,
            int retrievedDocumentCount,
            List<Document> retrievedDocuments,
            boolean expectedAbstention,
            boolean actualAbstention,
            boolean abstentionCorrect,
            boolean relevanceEvaluated,
            boolean answerRelevant,
            boolean citationsValid,
            boolean passed,
            List<SourceReference> retrievedSources
    ) {
        public EvaluationReport {
            retrievedSources = List.copyOf(retrievedSources);
        }
    }

    public record SourceReference(
            String citationId,
            String sourceId
    ) {}
}