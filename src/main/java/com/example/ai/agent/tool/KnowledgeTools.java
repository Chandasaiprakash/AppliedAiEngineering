package com.example.ai.agent.tool;

import com.example.ai.agent.dto.KnowledgeEvidence;
import com.example.ai.agent.dto.KnowledgeSearchResult;
import com.example.ai.agent.security.ToolAuthorizationService;
import com.example.ai.constants.DocumentMetadata;
import com.example.ai.service.ContextBudgeter;
import com.example.ai.service.RetrievalStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Slf4j
@RequiredArgsConstructor
public class KnowledgeTools {
    private final RetrievalStrategy retrieval;
    private final ContextBudgeter budgeter;
    private final ToolAuthorizationService authorization;

    @Tool(name = "search_knowledge_base",
          description = "Find policy evidence for banking rules, compensation and reversal deadlines. Returns citation IDs.")
    public KnowledgeSearchResult searchKnowledgeBase(
            @ToolParam(description = "Standalone policy question, at most 500 characters") String query,
            ToolContext context) {
        var user = authorization.requireUser(context, "SCOPE_rag.read");
        var request = AgentRequestContext.from(context);
        request.markSearched();
        if (query == null || query.isBlank() || query.length() > 500) {
            return new KnowledgeSearchResult("INVALID_QUERY", List.of());
        }
        log.info("Executing search_knowledge_base");
        var hits = retrieval.retrieve(user, query.strip(), 5, RetrievalStrategy.Mode.RERANKED);
        var evidence = new ArrayList<KnowledgeEvidence>();
        for (var doc : budgeter.select(hits, 2400)) {
            String source = DocumentMetadata.sourceId(doc.getMetadata());
            if (source.isBlank()) source = doc.getId();
            String page = Objects.toString(doc.getMetadata().get(DocumentMetadata.PAGE_NUMBER), null);
            String label = request.addSource(page == null ? source : source + " (p. " + page + ")");
            evidence.add(new KnowledgeEvidence(label, source, page, "[" + label + "] " + doc.getText()));
        }
        return new KnowledgeSearchResult(evidence.isEmpty() ? "NO_EVIDENCE" : "FOUND", evidence);
    }
}
