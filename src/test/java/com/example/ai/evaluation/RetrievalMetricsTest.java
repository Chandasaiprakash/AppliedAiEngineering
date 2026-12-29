package com.example.ai.evaluation;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class RetrievalMetricsTest {

    private final RetrievalMetrics metrics =
            new RetrievalMetrics();

    @Test
    void shouldCalculateRetrievalMetrics() {

        List<Document> retrieved = List.of(
                new Document(
                        "Chunk from A",
                        Map.of("sourceId", "A")
                ),
                new Document(
                        "Chunk from X",
                        Map.of("sourceId", "X")
                ),
                new Document(
                        "Chunk from B",
                        Map.of("sourceId", "B")
                ),
                new Document(
                        "Chunk from Y",
                        Map.of("sourceId", "Y")
                ),
                new Document(
                        "Chunk from Z",
                        Map.of("sourceId", "Z")
                )
        );

        Set<String> expected = Set.of("A", "B", "C");

        var result = metrics.evaluate(
                retrieved,
                expected,
                5
        );

        assertThat(result.precisionAtK()).isEqualTo(0.4);
        assertThat(result.recallAtK()).isCloseTo(
                0.6667,
                org.assertj.core.data.Offset.offset(0.001)
        );
        assertThat(result.reciprocalRank()).isEqualTo(1.0);
    }
}