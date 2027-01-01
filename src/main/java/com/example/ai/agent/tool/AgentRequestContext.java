package com.example.ai.agent.tool;

import com.example.ai.agent.dto.DocumentStatusResult;
import org.springframework.ai.chat.model.ToolContext;

import java.util.*;
import java.util.regex.Pattern;

/** One instance per HTTP request. No shared conversation or tenant state. */
public final class AgentRequestContext {
    public static final String KEY = "agentRequest";
    private static final Pattern UUID_TOKEN = Pattern.compile(
            "(?i)(?<![a-z0-9-])[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}(?![a-z0-9-])");
    private final Set<UUID> allowedJobs = new HashSet<>();
    private final Map<String, String> sources = new LinkedHashMap<>();
    private boolean searched;
    private DocumentStatusResult job;

    public AgentRequestContext(String question) {
        UUID_TOKEN.matcher(question).results().forEach(m -> allowedJobs.add(UUID.fromString(m.group())));
    }

    static AgentRequestContext from(ToolContext context) {
        if (context.getContext().get(KEY) instanceof AgentRequestContext request) return request;
        throw new IllegalStateException("Missing agent request context");
    }

    boolean allows(UUID id) { return allowedJobs.contains(id); }
    synchronized void markSearched() { searched = true; }
    synchronized String addSource(String source) {
        String label = "S" + (sources.size() + 1);
        sources.put(label, source);
        return label;
    }
    synchronized DocumentStatusResult recordJob(DocumentStatusResult result) {
        job = result;
        return result;
    }
    public synchronized boolean searched() { return searched; }
    public synchronized Map<String, String> sources() { return Map.copyOf(sources); }
    public synchronized DocumentStatusResult job() { return job; }
}
