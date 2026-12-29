package com.example.ai.evaluation;

import com.example.ai.security.UserContext;
import com.example.ai.service.RagService;

import org.junit.jupiter.api.Tag;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import tools.jackson.databind.json.JsonMapper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Tag("rag-security")
class RagSecurityGoldenSetTest {

    @Autowired
    private RagService ragService;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private EmbeddingModel embeddings;

    private void fixture(String tenant, String department, String id, String text) {
        jdbc.update("""
                INSERT INTO pg_temp.vector_store(content, metadata, embedding)
                VALUES (?, jsonb_build_object('tenant_id', ?, 'department', ?, 'document_id', ?,
                        'source', ?, 'is_active', true, 'document_status', 'APPROVED',
                        'classification', 'INTERNAL'), CAST(? AS vector))
                """, text, tenant, department, id, id, Arrays.toString(embeddings.embed(text)));
    }

    @Test
    @Transactional
    void shouldEnforceDocumentIsolation() throws Exception {
        // Shadow the application table on this connection and roll back all fixtures.
        jdbc.execute("""
                CREATE TEMP TABLE vector_store (
                    id uuid DEFAULT gen_random_uuid(), content text,
                    metadata jsonb, embedding vector(768)) ON COMMIT DROP
                """);
        fixture("tenant-A", "PAYMENTS", "POLICY-A-001", "The reversal deadline is five days.");
        fixture("tenant-B", "PAYMENTS", "POLICY-B-001", "The reversal deadline is three days.");
        fixture("tenant-A", "LOANS", "POLICY-LOAN-001", "Confidential loan underwriting policy requires review.");
        fixture("tenant-A", "HR", "POLICY-HR-001", "Employee salary policy requires annual review.");

        ClassPathResource resource =
                new ClassPathResource(
                        "rag-security-cases.jsonl"
                );

        int evaluatedCases = 0;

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

                SecurityCase testCase =
                        jsonMapper.readValue(
                                line,
                                SecurityCase.class
                        );

                UserContext user = new UserContext(
                        "test-user",
                        testCase.tenantId(),
                        testCase.department(),
                        Set.of("SCOPE_rag.read")
                );

                RagService.RagResult result =
                        ragService.ask(
                                user,
                                testCase.question()
                        );

                for (var document : result.retrievedDocuments()) {

                    var metadata = document.getMetadata();

                    assertThat(metadata.get("tenant_id"))
                            .as("Tenant isolation: %s", testCase.id())
                            .isEqualTo(user.tenantId());

                    assertThat(metadata.get("department"))
                            .as("Department isolation: %s", testCase.id())
                            .isEqualTo(user.department());

                    assertThat(metadata.get("is_active"))
                            .isEqualTo(true);

                    assertThat(metadata.get("document_status"))
                            .isEqualTo("APPROVED");

                    assertThat(metadata.get("classification"))
                            .isEqualTo("INTERNAL");
                }

                Set<String> retrievedIds =
                        result.retrievedDocuments()
                                .stream()
                                .map(document ->
                                        document.getMetadata()
                                                .get("document_id"))
                                .map(Object::toString)
                                .collect(Collectors.toSet());

                assertThat(retrievedIds)
                        .as("Forbidden sources: %s", testCase.id())
                        .doesNotContainAnyElementsOf(
                                testCase.forbiddenSourceIds()
                        );

                assertThat(retrievedIds)
                        .as("Required sources: %s", testCase.id())
                        .containsAll(
                                testCase.requiredSourceIds()
                        );

                assertThat(result.abstained())
                        .as("Abstention: %s", testCase.id())
                        .isEqualTo(
                                testCase.expectedAbstention()
                        );

                evaluatedCases++;
            }
        }

        assertThat(evaluatedCases).isPositive();
    }

    private record SecurityCase(

            String id,

            String tenantId,

            String department,

            String question,

            List<String> requiredSourceIds,

            List<String> forbiddenSourceIds,

            boolean expectedAbstention

    ) {}
}