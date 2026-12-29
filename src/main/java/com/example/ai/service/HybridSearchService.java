package com.example.ai.service;

import com.example.ai.dto.HybridSearchResult;
import com.example.ai.dto.RerankedChunk;
import com.example.ai.security.TenantDatabaseExecutor;
import com.example.ai.security.UserContext;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.example.ai.constants.DocumentMetadata.*;

@Service
public class HybridSearchService implements RetrievalStrategy {


    private final NamedParameterJdbcTemplate jdbc;
    private final EmbeddingModel embeddings;
    private final TenantDatabaseExecutor tenantDb;
    private final LightweightReranker reranker;
    private final JsonMapper mapper;
    private final Mode mode;
    private final double threshold;

    public HybridSearchService(NamedParameterJdbcTemplate jdbc, EmbeddingModel embeddings,
                               TenantDatabaseExecutor tenantDb, LightweightReranker reranker,
                               JsonMapper mapper, @Value("${app.rag.strategy:HYBRID}") Mode mode,
                               @Value("${app.rag.similarity-threshold:0.35}") double threshold) {
        this.jdbc = jdbc;
        this.embeddings = embeddings;
        this.tenantDb = tenantDb;
        this.reranker = reranker;
        this.mapper = mapper;
        this.mode = mode;
        this.threshold = threshold;
    }

    // Both branches are scoped before ranking. Keep the CTE inlineable for index scans.
    private static final String SQL = """
            WITH eligible AS NOT MATERIALIZED (
                SELECT * FROM vector_store
                WHERE metadata ->> 'tenant_id' = :tenant
                  AND metadata ->> 'department' = :department
                  AND metadata ->> 'is_active' = 'true'
                  AND metadata ->> 'document_status' = 'APPROVED'
                  AND metadata ->> 'classification' = 'INTERNAL'
            ), semantic AS (
                SELECT id, embedding <=> CAST(:embedding AS vector) AS distance
                FROM eligible
                WHERE :semantic AND embedding IS NOT NULL
                ORDER BY distance, id LIMIT :depth
            ), lexical AS (
                SELECT id, ts_rank_cd(to_tsvector('english', coalesce(content,'')), q) AS score
                FROM eligible, websearch_to_tsquery('english', :question) q
                WHERE :lexical AND to_tsvector('english', coalesce(content,'')) @@ q
                ORDER BY score DESC, id LIMIT :depth
            ), s AS (
                SELECT id, 1 - distance AS similarity,
                       row_number() OVER (ORDER BY distance, id) AS sr
                FROM semantic WHERE 1 - distance >= :threshold
            ), l AS (
                SELECT id, row_number() OVER (ORDER BY score DESC, id) AS lr FROM lexical
            )
            SELECT d.id, d.content, d.metadata, s.similarity, s.sr, l.lr,
                   coalesce(1.0/(60+s.sr),0) + coalesce(1.0/(60+l.lr),0) AS rrf
            FROM s FULL JOIN l USING (id)
            JOIN eligible d ON d.id = coalesce(s.id,l.id)
            ORDER BY rrf DESC, d.id LIMIT :depth
            """;

    @Override
    public List<Document> retrieve(UserContext user, String question, int topK) {
        return retrieve(user, question, topK, mode);
    }

    @Override
    public List<Document> retrieve(UserContext user, String question, int topK, Mode strategy) {
        if (topK < 1 || topK > 20) throw new IllegalArgumentException("Expected topK between 1 and 20");
        boolean semantic = strategy != Mode.LEXICAL;
        Map<String,Object> args = new HashMap<>();
        args.put("tenant", user.tenantId());
        args.put("department", user.department());
        args.put("semantic", semantic);
        args.put("lexical", strategy != Mode.SEMANTIC);
        args.put("question", question);
        args.put("threshold", threshold);
        args.put("depth", 20);
        // No open JDBC transaction during Ollama inference.
        args.put("embedding", semantic ? vector(question) : null);

        List<Document> rows = tenantDb.execute(user, () -> jdbc.query(SQL, args, (rs, i) -> {
            Map<String,Object> metadata = mapper.readValue(rs.getString("metadata"), new TypeReference<>() {});
            metadata.put("rrf", rs.getDouble("rrf"));
            for (String key : List.of("sr", "lr", "similarity")) {
                Object value = rs.getObject(key);
                if (value != null) metadata.put(key, value);
            }
            return new Document(rs.getString("id"), rs.getString("content"), metadata);
        }));
        if (strategy != Mode.RERANKED || rows.isEmpty()) return rows.stream().limit(topK).toList();

        var byId = rows.stream().collect(Collectors.toMap(Document::getId, Function.identity()));
        var candidates = rows.stream().map(HybridSearchService::hybrid).toList();
        return reranker.rerank(question, candidates, topK).stream().map(r -> {
            Document doc = byId.get(r.chunkId());
            var metadata = new HashMap<>(doc.getMetadata());
            metadata.put("rerank_score", r.rerankScore());
            metadata.put("final_rank", r.finalRank());
            return new Document(doc.getId(), doc.getText(), metadata);
        }).toList();
    }

    private String vector(String question) {
        float[] vector = embeddings.embed(question);
        if (vector.length != 768) throw new IllegalStateException("Unexpected embedding dimensions");
        for (float value : vector) {
            if (!Float.isFinite(value)) throw new IllegalStateException("Invalid embedding");
        }
        return Arrays.toString(vector);
    }

    public static HybridSearchResult hybrid(Document d) {
        var m = d.getMetadata();
        return new HybridSearchResult(d.getId(), d.getText(), (String) m.get(SOURCE),
                Objects.toString(m.get(PAGE_NUMBER), null), (Long) m.get("sr"), (Long) m.get("lr"),
                (Double) m.get("rrf"));
    }

    public static RerankedChunk ranked(Document d) {
        var h = hybrid(d);
        return new RerankedChunk(h.chunkId(), h.content(), h.source(), h.pageNumber(),
                h.semanticRank(), h.lexicalRank(), h.rrfScore(),
                (Double) d.getMetadata().get("rerank_score"), (Integer) d.getMetadata().get("final_rank"));
    }
}
