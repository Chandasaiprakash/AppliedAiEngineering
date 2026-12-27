package com.example.ai.service;

import com.example.ai.dto.HybridSearchResult;

import lombok.RequiredArgsConstructor;

import org.springframework.ai.embedding.EmbeddingModel;

import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.stereotype.Service;

import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HybridSearchService {

    private final EmbeddingModel embeddingModel;

    private final JdbcTemplate jdbcTemplate;

    private static final int EMBEDDING_DIMENSIONS = 768;

    private static final int RRF_CONSTANT = 60;

    private static final int CANDIDATE_LIMIT = 20;

    private static final int FINAL_TOP_K = 5;

    private static final String HYBRID_SQL = """

        WITH query_data AS (

            SELECT
                CAST(? AS vector) AS query_embedding,

                websearch_to_tsquery(
                    'english',
                    ?
                ) AS lexical_query

        ),

        semantic_candidates AS (

            SELECT
                d.id,

                ROW_NUMBER() OVER (
                    ORDER BY
                        d.embedding <=> q.query_embedding,
                        d.id
                ) AS semantic_rank

            FROM vector_store d

            CROSS JOIN query_data q

            WHERE
                d.metadata ->> 'tenant_id' = ?

            ORDER BY
                d.embedding <=> q.query_embedding,
                d.id

            LIMIT ?

        ),

        lexical_candidates AS (

            SELECT
                d.id,

                ROW_NUMBER() OVER (
                    ORDER BY
                        ts_rank_cd(
                            d.content_tsv,
                            q.lexical_query
                        ) DESC,
                        d.id
                ) AS lexical_rank

            FROM vector_store d

            CROSS JOIN query_data q

            WHERE
                d.metadata ->> 'tenant_id' = ?

                AND d.content_tsv @@ q.lexical_query

            ORDER BY
                ts_rank_cd(
                    d.content_tsv,
                    q.lexical_query
                ) DESC,
                d.id

            LIMIT ?

        ),

        ranked_candidates AS (

            SELECT
                id,
                semantic_rank AS rank

            FROM semantic_candidates

            UNION ALL

            SELECT
                id,
                lexical_rank AS rank

            FROM lexical_candidates

        ),

        fused_results AS (

            SELECT
                id,

                SUM(
                    1.0 / (? + rank)
                ) AS rrf_score

            FROM ranked_candidates

            GROUP BY id

        )

        SELECT

            d.id::text AS chunk_id,

            d.content,

            d.metadata ->> 'source' AS source,

            d.metadata ->> 'page_number' AS page_number,

            s.semantic_rank,

            l.lexical_rank,

            f.rrf_score

        FROM fused_results f

        JOIN vector_store d
            ON d.id = f.id

        LEFT JOIN semantic_candidates s
            ON s.id = d.id

        LEFT JOIN lexical_candidates l
            ON l.id = d.id

        ORDER BY
            f.rrf_score DESC,
            d.id

        LIMIT ?

        """;

    public List<HybridSearchResult> search(
            String query,
            String tenantId) {

        // STEP 1: Generate query embedding

        float[] queryVector =
                embeddingModel.embed(query);

        // STEP 2: Validate dimensions and values

        if (queryVector == null ||
                queryVector.length != EMBEDDING_DIMENSIONS) {

            throw new IllegalStateException(
                    "Invalid query embedding dimensions"
            );
        }

        for (float value : queryVector) {

            if (!Float.isFinite(value)) {
                throw new IllegalStateException(
                        "Embedding contains invalid numeric values"
                );
            }
        }

        // STEP 3: Convert vector into pgvector literal

        String vectorLiteral = toVectorLiteral(queryVector);

        // STEP 4: Execute hybrid SQL

        return jdbcTemplate.query(

                HYBRID_SQL,

                ps -> {

                    ps.setString(1, vectorLiteral);

                    ps.setString(2, query);

                    ps.setString(3, tenantId);

                    ps.setInt(4, CANDIDATE_LIMIT);

                    ps.setString(5, tenantId);

                    ps.setInt(6, CANDIDATE_LIMIT);

                    ps.setInt(7, RRF_CONSTANT);

                    ps.setInt(8, FINAL_TOP_K);

                },

                (rs, rowNum) -> mapResult(rs)

        );
    }

    private String toVectorLiteral(float[] vector) {

        return Arrays.stream(
                        convertToDouble(vector)
                )
                .mapToObj(Double::toString)
                .collect(
                        Collectors.joining(",", "[", "]")
                );
    }

    private double[] convertToDouble(float[] vector) {

        double[] result = new double[vector.length];

        for (int i = 0; i < vector.length; i++) {
            result[i] = vector[i];
        }

        return result;
    }

    private HybridSearchResult mapResult(ResultSet rs)
            throws SQLException {

        long semanticRankValue =
                rs.getLong("semantic_rank");

        Long semanticRank = rs.wasNull()
                ? null
                : semanticRankValue;

        long lexicalRankValue =
                rs.getLong("lexical_rank");

        Long lexicalRank = rs.wasNull()
                ? null
                : lexicalRankValue;

        return new HybridSearchResult(

                rs.getString("chunk_id"),

                rs.getString("content"),

                rs.getString("source"),

                rs.getString("page_number"),

                semanticRank,

                lexicalRank,

                rs.getDouble("rrf_score")
        );
    }
}