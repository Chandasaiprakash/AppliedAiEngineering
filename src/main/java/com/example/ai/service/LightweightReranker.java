package com.example.ai.service;

import com.example.ai.dto.HybridSearchResult;
import com.example.ai.dto.RerankedChunk;

import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class LightweightReranker {

    private static final Pattern TOKEN_PATTERN =
            Pattern.compile(
                    "[\\p{L}\\p{N}]+(?:[-_][\\p{L}\\p{N}]+)*"
            );

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "is", "are", "was",
            "were", "of", "to", "in", "on", "for",
            "and", "or", "what", "how", "when",
            "where", "which"
    );

    public List<RerankedChunk> rerank(
            String query,
            List<HybridSearchResult> candidates,
            int topK) {

        if (topK <= 0) {
            throw new IllegalArgumentException(
                    "topK must be positive"
            );
        }

        Set<String> queryTerms = tokenize(query);

        if (queryTerms.isEmpty()) {
            throw new IllegalArgumentException(
                    "No searchable query terms"
            );
        }

        List<ScoredChunk> scored = candidates.stream()
                .map(candidate -> new ScoredChunk(
                        candidate,
                        calculateScore(
                                query,
                                queryTerms,
                                candidate.content()
                        )
                ))
                .sorted(
                        Comparator.comparingDouble(
                                        ScoredChunk::score
                                ).reversed()
                                .thenComparing(
                                        s -> s.chunk().chunkId()
                                )
                )
                .limit(topK)
                .toList();

        List<RerankedChunk> results = new ArrayList<>();

        for (int i = 0; i < scored.size(); i++) {

            ScoredChunk scoredChunk = scored.get(i);
            HybridSearchResult chunk = scoredChunk.chunk();

            results.add(
                    new RerankedChunk(
                            chunk.chunkId(),
                            chunk.content(),
                            chunk.source(),
                            chunk.pageNumber(),
                            chunk.semanticRank(),
                            chunk.lexicalRank(),
                            chunk.rrfScore(),
                            scoredChunk.score(),
                            i + 1
                    )
            );
        }

        return List.copyOf(results);
    }

    private double calculateScore(
            String query,
            Set<String> queryTerms,
            String content) {

        Set<String> documentTerms = tokenize(content);

        if (documentTerms.isEmpty()) {
            return 0.0;
        }

        long overlap = queryTerms.stream()
                .filter(documentTerms::contains)
                .count();

        double coverage =
                (double) overlap / queryTerms.size();

        Set<String> union = new HashSet<>(queryTerms);
        union.addAll(documentTerms);

        double jaccard =
                (double) overlap / union.size();

        double exactPhrase =
                content.toLowerCase(Locale.ROOT)
                        .contains(query.toLowerCase(Locale.ROOT))
                        ? 1.0
                        : 0.0;

        return (0.50 * coverage)
                + (0.20 * jaccard)
                + (0.30 * exactPhrase);
    }

    private Set<String> tokenize(String text) {

        var matcher = TOKEN_PATTERN.matcher(
                text.toLowerCase(Locale.ROOT)
        );

        Set<String> tokens = new HashSet<>();

        while (matcher.find()) {

            String token = matcher.group();

            if (!STOP_WORDS.contains(token)) {
                tokens.add(token);
            }
        }

        return tokens;
    }

    private record ScoredChunk(
            HybridSearchResult chunk,
            double score
    ) {}
}