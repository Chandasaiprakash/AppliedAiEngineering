package com.example.ai.service;

import com.example.ai.security.TenantDatabaseExecutor;
import com.example.ai.security.UserContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.util.Arrays;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named = "RAG_TEST_URL", matches = ".+")
class RetrievalDatabaseTest {
    @Test
    void allModesIsolateCandidatesOnOneReusedConnection() {
        var embeddings = mock(EmbeddingModel.class);
        float[] vector = new float[768];
        vector[0] = 1;
        when(embeddings.embed("reversal")).thenReturn(vector);

        try (var db = new SingleConnectionDataSource(System.getenv("RAG_TEST_URL"), true)) {
            var jdbc = new JdbcTemplate(db);
            jdbc.execute("""
                    CREATE TEMP TABLE vector_store (
                        id uuid DEFAULT gen_random_uuid(), content text,
                        metadata jsonb, embedding vector(768))
                    """);
            jdbc.update("""
                    INSERT INTO vector_store(content, metadata, embedding)
                    SELECT 'reversal', jsonb_build_object('tenant_id', tenant, 'department', dept,
                        'is_active', active, 'classification', classification,
                        'document_status', status, 'source', tenant), CAST(? AS vector)
                    FROM (VALUES ('A','PAYMENTS',true,'INTERNAL','APPROVED'),
                                 ('B','PAYMENTS',true,'INTERNAL','APPROVED'),
                                 ('A','LOANS',true,'INTERNAL','APPROVED'),
                                 ('A','PAYMENTS',false,'INTERNAL','APPROVED'),
                                 ('A','PAYMENTS',true,'PRIVATE','APPROVED'),
                                 ('A','PAYMENTS',true,'INTERNAL','PENDING'))
                         AS fixture(tenant,dept,active,classification,status)
                    """, Arrays.toString(vector));
            var tx = new TransactionTemplate(new DataSourceTransactionManager(db));
            var strategy = new HybridSearchService(new NamedParameterJdbcTemplate(jdbc),
                    embeddings, new TenantDatabaseExecutor(jdbc), new LightweightReranker(),
                    JsonMapper.builder().build(), RetrievalStrategy.Mode.HYBRID, .35);
            for (var mode : RetrievalStrategy.Mode.values()) {
                for (String tenant : Set.of("A", "B")) {
                    var user = new UserContext("test", tenant, "PAYMENTS", Set.of("SCOPE_rag.read"));
                    var docs = tx.execute(status -> strategy.retrieve(user, "reversal", 5, mode));
                    assertThat(docs).hasSize(1);
                    assertThat(docs.getFirst().getMetadata()).containsEntry("source", tenant);
                    assertThat(jdbc.queryForObject("select nullif(current_setting('app.tenant_id',true),'')",
                            String.class)).isNull();
                }
            }
            verify(embeddings, times(6)).embed("reversal");
        }
    }
}
