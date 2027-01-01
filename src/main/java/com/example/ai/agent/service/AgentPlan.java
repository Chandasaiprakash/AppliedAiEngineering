package com.example.ai.agent.service;

import java.util.List;
import java.util.regex.Pattern;

/** Deliberately small English grammar for one job and one independent policy question. */
record AgentPlan(String jobId, boolean wantsJob, String policyQuery, boolean conditional,
                 String clarification) {
    private static final Pattern UUID = Pattern.compile(
            "(?i)(?<![a-z0-9-])[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}(?![a-z0-9-])");
    private static final Pattern JOB = Pattern.compile(
            "(?i)\\b(job|ingestion|uploaded|upload|indexing|indexed|processed|processing)\\b");
    private static final Pattern POLICY = Pattern.compile(
            "(?i)\\b(polic(?:y|ies)|compensation|refunds?|reversals?|deadline|rules?|procedure|ATM)\\b");
    private static final Pattern CONDITION = Pattern.compile("(?i)\\b(if|when|once|after|unless|provided)\\b");
    private static final Pattern COMPLETION = Pattern.compile(
            "(?i)\\b(?:if|when|once|after)\\s+(?:(?:it|the job|the upload|the document|ingestion)\\s+)?" +
            "(?:(?:is|has|was|has been)\\s+)?(?:completed|complete|completes|indexed|finished|succeeds|successful)\\b");

    static AgentPlan parse(String question) {
        List<String> ids = UUID.matcher(question).results().map(m -> m.group()).distinct().toList();
        if (ids.size() > 1) return clarify("Please check one ingestion job at a time.");
        String id = ids.isEmpty() ? null : ids.getFirst();
        boolean job = id != null || JOB.matcher(question).find();
        boolean policy = POLICY.matcher(question).find();
        if (!job && !policy) return clarify("Ask about a banking policy or provide an ingestion job UUID.");
        boolean conditional = job && policy && CONDITION.matcher(question).find();
        if (conditional && (!COMPLETION.matcher(question).find() ||
                Pattern.compile("(?i)\\b(not|unless|never|failed|pending)\\b").matcher(question).find())) {
            return clarify("Please ask for an independent policy search or say 'if completed' after the job ID.");
        }
        if (conditional && id == null) return clarify("Please provide the job UUID to check completion first.");
        String query = null;
        if (policy) {
            // Avoid sending the job ID and status lookup clause to the embedding model.
            query = UUID.matcher(question).replaceAll(" ").strip();
            for (String clause : query.split("(?i)\\s+and\\s+|[;,.]\\s*")) {
                if (job && POLICY.matcher(clause).find() && !JOB.matcher(clause).find()) {
                    query = clause.strip();
                    break;
                }
            }
            query = query.replaceFirst("(?i)^(?:find|retrieve|search for|explain)\\s+(?:the\\s+)?", "")
                    .replaceAll("[?.!]+$", "").strip();
            if (query.isEmpty() || query.length() > 500) return clarify("Please shorten the policy question.");
        }
        return new AgentPlan(id, job, query, conditional, null);
    }

    private static AgentPlan clarify(String message) {
        return new AgentPlan(null, false, null, false, message);
    }
}
