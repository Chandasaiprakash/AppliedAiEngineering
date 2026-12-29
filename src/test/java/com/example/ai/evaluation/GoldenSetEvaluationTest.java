package com.example.ai.evaluation;

import com.example.ai.service.RagService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Tag("rag-golden")
class GoldenSetEvaluationTest {

    private static final int K = 5;

    private static final Pattern CITATION_PATTERN =
            Pattern.compile("\\[S\\d+]");

    @Autowired
    private RagService ragService;

    private final RetrievalMetrics retrievalMetrics = new RetrievalMetrics();

    private final CitationValidator citationValidator = new CitationValidator();

    @Autowired
    private JsonMapper jsonMapper;

    @Value("${app.rag.evaluation.tenant-id:local-dev}")
    private String tenantId;

    @Test
    void shouldEvaluateGoldenDataset() throws IOException {

        List<GoldenCase> goldenCases = loadGoldenCases();

        assertThat(goldenCases)
                .as("Golden evaluation dataset must not be empty")
                .isNotEmpty();

        List<String> failures = new ArrayList<>();

        double totalPrecision = 0.0;
        double totalRecall = 0.0;
        double totalMrr = 0.0;

        int retrievalEvaluatedCases = 0;
        int passedCases = 0;

        System.out.println("\n========== RAG GOLDEN EVALUATION ==========");

        for (GoldenCase testCase : goldenCases) {

            System.out.println("\nEvaluating: " + testCase.id());

            // 1. Execute the actual RAG pipeline.
            RagService.RagResult result = ragService.ask(
                    tenantId,
                    testCase.question()
            );

            // 2. Calculate retrieval metrics when relevant sources are known.
            List<String> expectedIds = testCase.relevantSourceIds() == null
                    ? List.of()
                    : testCase.relevantSourceIds();

            RetrievalMetrics.Scores retrievalScores = null;

            if (!expectedIds.isEmpty()) {

                Set<String> expectedSourceIds =
                        new HashSet<>(expectedIds);

                retrievalScores = retrievalMetrics.evaluate(
                        result.retrievedDocuments(),
                        expectedSourceIds,
                        K
                );

                totalPrecision += retrievalScores.precisionAtK();
                totalRecall += retrievalScores.recallAtK();
                totalMrr += retrievalScores.reciprocalRank();

                retrievalEvaluatedCases++;
            }

            // 3. Validate citation references against this request's sources.
            boolean citationsValid =
                    citationValidator.hasOnlyValidCitations(
                            result.answer(),
                            result.validCitationIds()
                    );

            // 4. A generated answer should contain at least one citation.
            boolean citationPresent =
                    result.abstained()
                            || CITATION_PATTERN.matcher(result.answer()).find();

            // 5. Verify expected abstention behavior.
            boolean abstentionCorrect =
                    result.abstained() == testCase.expectAbstention();

            // 6. Verify that the API produced a usable answer.
            boolean answerPresent =
                    result.answer() != null
                            && !result.answer().isBlank();

            // 7. Require at least one known relevant source for supported cases.
            boolean retrievalHit =
                    retrievalScores == null
                            || retrievalScores.recallAtK() > 0.0;

            boolean passed =
                    answerPresent
                            && citationsValid
                            && citationPresent
                            && abstentionCorrect
                            && retrievalHit;

            if (passed) {
                passedCases++;
            } else {
                failures.add(
                        "Case " + testCase.id()
                                + " failed: "
                                + "answerPresent=" + answerPresent
                                + ", citationsValid=" + citationsValid
                                + ", citationPresent=" + citationPresent
                                + ", abstentionCorrect=" + abstentionCorrect
                                + ", retrievalHit=" + retrievalHit
                );
            }

            printCaseResult(
                    testCase,
                    result,
                    retrievalScores,
                    citationsValid,
                    abstentionCorrect,
                    passed
            );
        }

        // 8. Print aggregate results.
        int totalCases = goldenCases.size();

        System.out.println("\n========== AGGREGATE RESULTS ==========");
        System.out.println("Total cases: " + totalCases);
        System.out.println("Passed cases: " + passedCases);
        System.out.println("Failed cases: " + (totalCases - passedCases));

        if (retrievalEvaluatedCases > 0) {

            System.out.printf(
                    "Average Precision@%d: %.4f%n",
                    K,
                    totalPrecision / retrievalEvaluatedCases
            );

            System.out.printf(
                    "Average Recall@%d: %.4f%n",
                    K,
                    totalRecall / retrievalEvaluatedCases
            );

            System.out.printf(
                    "Average MRR: %.4f%n",
                    totalMrr / retrievalEvaluatedCases
            );
        }

        failures.forEach(System.err::println);

        assertThat(failures)
                .as("RAG golden evaluation failures")
                .isEmpty();
    }

    private List<GoldenCase> loadGoldenCases() throws IOException {

        ClassPathResource resource =
                new ClassPathResource("rag-golden-cases.jsonl");

        List<GoldenCase> cases = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                        resource.getInputStream(),
                        StandardCharsets.UTF_8
                )
        )) {

            String line;

            while ((line = reader.readLine()) != null) {

                if (line.isBlank()) {
                    continue;
                }

                GoldenCase goldenCase =
                        jsonMapper.readValue(line, GoldenCase.class);

                cases.add(goldenCase);
            }
        }

        return cases;
    }

    private void printCaseResult(
            GoldenCase testCase,
            RagService.RagResult result,
            RetrievalMetrics.Scores scores,
            boolean citationsValid,
            boolean abstentionCorrect,
            boolean passed
    ) {

        System.out.println("Question: " + testCase.question());

        System.out.println(
                "Expected sources: " + testCase.relevantSourceIds()
        );

        System.out.println(
                "Retrieved sources: " + result.citationSources().values()
        );

        if (scores != null) {
            System.out.printf(
                    "Precision@%d: %.4f | Recall@%d: %.4f | MRR: %.4f%n",
                    K,
                    scores.precisionAtK(),
                    K,
                    scores.recallAtK(),
                    scores.reciprocalRank()
            );
        } else {
            System.out.println("Retrieval metrics: N/A (no expected source IDs)");
        }

        System.out.println("Citations valid: " + citationsValid);
        System.out.println("Abstention correct: " + abstentionCorrect);
        System.out.println("Actual abstention: " + result.abstained());

        System.out.println("Expected answer: " + testCase.expectedAnswer());
        System.out.println("Generated answer: " + result.answer());

        System.out.println("Case result: " + (passed ? "PASS" : "FAIL"));
    }

    private record GoldenCase(
            String id,
            String question,
            List<String> relevantSourceIds,
            String expectedAnswer,
            boolean expectAbstention
    ) {}
}