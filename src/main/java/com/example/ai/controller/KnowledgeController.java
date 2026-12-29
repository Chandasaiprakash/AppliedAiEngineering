package com.example.ai.controller;

import com.example.ai.dto.*;
import com.example.ai.security.CurrentUserService;
import com.example.ai.service.HybridSearchService;
import com.example.ai.service.RagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.IntStream;

import static com.example.ai.constants.DocumentMetadata.*;
import static com.example.ai.service.RetrievalStrategy.Mode;

@RestController
@RequestMapping("/api/v1/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {
    private final CurrentUserService users;
    private final com.example.ai.service.RetrievalStrategy search;
    private final RagService rag;

    @PostMapping("/search")
    public List<RetrievedChunk> search(@Valid @RequestBody KnowledgeSearchRequest request) {
        return search.retrieve(users.getCurrentUser(), request.query(), 5, Mode.SEMANTIC).stream()
                .map(d -> new RetrievedChunk(d.getId(), d.getText(), (String) d.getMetadata().get(SOURCE),
                        Objects.toString(d.getMetadata().get(PAGE_NUMBER), null),
                        (String) d.getMetadata().get(DOCUMENT_ID), (Double) d.getMetadata().get("similarity")))
                .toList();
    }

    @PostMapping("/hybrid-search")
    public List<HybridSearchResult> hybrid(@Valid @RequestBody KnowledgeSearchRequest request) {
        return search.retrieve(users.getCurrentUser(), request.query(), 5, Mode.HYBRID).stream()
                .map(HybridSearchService::hybrid).toList();
    }

    @PostMapping("/advanced-search")
    public List<RerankedChunk> advanced(@Valid @RequestBody KnowledgeSearchRequest request) {
        return search.retrieve(users.getCurrentUser(), request.query(), 5, Mode.RERANKED).stream()
                .map(HybridSearchService::ranked).toList();
    }

    @PostMapping("/ask")
    public RagAnswerResponse ask(@Valid @RequestBody RagQuestionRequest request) {
        return answer(request.question(), Mode.SEMANTIC);
    }

    @PostMapping("/hybridask")
    public RagAnswerResponse hybridAsk(@Valid @RequestBody RagQuestionRequest request) {
        return answer(request.question(), Mode.HYBRID);
    }

    private RagAnswerResponse answer(String question, Mode mode) {
        var result = rag.ask(users.getCurrentUser(), question, mode);
        var sources = IntStream.range(0, result.evidence().size()).mapToObj(i -> {
            var doc = result.evidence().get(i);
            var meta = doc.getMetadata();
            return new RagSource("S" + (i + 1), (String) meta.get(SOURCE),
                    Objects.toString(meta.get(PAGE_NUMBER), null), doc.getId(), (Double) meta.get("similarity"));
        }).toList();
        return new RagAnswerResponse(result.answer(), result.abstained(), sources);
    }
}
