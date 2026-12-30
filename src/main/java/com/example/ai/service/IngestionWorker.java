package com.example.ai.service;

import com.example.ai.security.TenantDatabaseExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class IngestionWorker {
    private final IngestionJobs jobs;
    private final DocumentIngestionService parser;
    private final EmbeddingModel embeddings;
    private final TenantDatabaseExecutor tenant;
    private final JdbcTemplate db;
    private final JsonMapper json;

    public void process(UUID event, String topic) {
        jobs.claim(event, topic).ifPresent(work -> {
            try {
                index(work);
            } catch (Exception ex) {
                log.warn("Ingestion {} attempt {} failed ({})", work.id(),work.attempt(),ex.getClass().getSimpleName());
                jobs.failed(work.id(),work.worker(),work.attempt(),ex instanceof IllegalArgumentException);
            }
        });
    }

    private void index(IngestionJobs.Work work) {
        var docs = parser.extract(work.pdf(),work.name(),work.document(),work.user());
        if (docs.size() > 2000) throw new IllegalArgumentException("PDF exceeds local chunk limit");
        var rows = new ArrayList<Object[]>();
        for (int i=0;i<docs.size();i+=8) {
            if (!jobs.renew(work)) return;
            var batch = docs.subList(i,Math.min(i+8,docs.size()));
            var vectors = embeddings.embed(batch.stream().map(d -> d.getText()).toList());
            if (vectors.size()!=batch.size()) throw new IllegalStateException("Incomplete embedding batch");
            for (int j=0;j<batch.size();j++) {
                var d = batch.get(j);
                float[] vector = vectors.get(j);
                if (vector.length!=768) throw new IllegalStateException("Unexpected vector dimensions");
                for (float value:vector) if (!Float.isFinite(value)) throw new IllegalStateException("Invalid embedding");
                rows.add(new Object[]{UUID.fromString(d.getId()),d.getText(),
                        json.writeValueAsString(d.getMetadata()),Arrays.toString(vector)});
            }
        }
        // Lock ownership and make every chunk visible in the same commit as COMPLETED.
        tenant.write(work.user(), () -> {
            int changed = db.update("""
                    UPDATE ingestion_job SET state='COMPLETED',chunks=?,worker=NULL,pdf=NULL,lease_until=NULL
                    WHERE id=? AND worker=?
                    """,rows.size(),work.id(),work.worker());
            if (changed==0) return;
            db.batchUpdate("""
                    INSERT INTO vector_store(id,content,metadata,embedding)
                    VALUES (?,?,CAST(? AS jsonb),CAST(? AS vector))
                    ON CONFLICT (id) DO UPDATE SET content=excluded.content,
                        metadata=excluded.metadata,embedding=excluded.embedding
                    """,rows);
        });
    }
}
