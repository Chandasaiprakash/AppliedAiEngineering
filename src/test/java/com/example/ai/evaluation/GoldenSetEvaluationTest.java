package com.example.ai.evaluation;

import com.example.ai.security.UserContext;
import com.example.ai.service.RagService;

import org.junit.jupiter.api.Tag;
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

    @Test
    void shouldEnforceDocumentIsolation() throws Exception {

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