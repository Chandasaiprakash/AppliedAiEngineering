package com.example.ai.agent.service;

import com.example.ai.agent.dto.DocumentStatusResult;
import com.example.ai.agent.security.ToolAuthorizationService;
import com.example.ai.agent.tool.AgentRequestContext;
import com.example.ai.agent.tool.DocumentTools;
import com.example.ai.agent.tool.KnowledgeTools;
import com.example.ai.evaluation.CitationValidator;
import com.example.ai.security.CurrentUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.regex.Pattern;

@Service
public class EnterpriseAgentService {
    private static final Logger log = LoggerFactory.getLogger(EnterpriseAgentService.class);
    private static final String SYSTEM = """
    You are a banking assistant with two tools.

    For ANY banking policy, compensation, refund,
    reversal or procedure question, invoke
    search_knowledge_base before answering.

    For document processing status, invoke
    get_document_ingestion_status using the
    provided job UUID.

    Never answer policy questions without searching.

    After receiving search results:
    - Answer using only retrieved evidence.
    - End factual statements with citations
      such as [S1].
    - Never invent facts or citations.

    Never describe tool calls in plain text.
    Keep answers concise.
    """;
    private static final Pattern LABEL = Pattern.compile("\\[S\\d+]");
    private final CitationValidator citations = new CitationValidator();
    private final ChatClient client;
    private final CurrentUserService users;
    private final KnowledgeTools knowledge;
    private final DocumentTools documents;

    public EnterpriseAgentService(ChatClient.Builder builder, CurrentUserService users,
                                  KnowledgeTools knowledge, DocumentTools documents) {
        this.client = builder.build();
        this.users = users;
        this.knowledge = knowledge;
        this.documents = documents;
    }

    public record Answer(String answer, Map<String, String> sources, DocumentStatusResult job) {}

    public Answer ask(String question) {
        var request = new AgentRequestContext(question);
        String text = client.prompt().system(SYSTEM)
                .messages(new UserMessage(question))
                .tools(knowledge, documents)
                .toolContext(Map.of(ToolAuthorizationService.USER_CONTEXT, users.getCurrentUser(),
                        AgentRequestContext.KEY, request))
                .call().content();
        log.info("Knowledge searched: {}", request.searched());
        log.info("Available citation IDs: {}",
                request.sources().keySet());
        log.info("Raw model response: {}", text);
        log.info("Job lookup executed: {}",

                request.job() != null);
        var job = request.job();
        var sources = request.sources();
        if (!request.searched()) {
            // Do not expose invented statuses or a textual imitation of a tool call.
            if (job == null) {
                return new Answer("I can search policies or check an upload. For upload status, include the job UUID.",
                        sources, null);
            }
            String summary = switch (job.status()) {
                case "INVALID_JOB_ID" -> "Please provide the full ingestion job UUID.";
                case "NOT_FOUND" -> "No accessible job was found for that ID.";
                default -> "Job " + job.jobId() + " is " + job.status() + ". Indexed chunks: " + job.chunkCount() + ".";
            };
            return new Answer(summary, sources, job);
        }
        if (sources.isEmpty()) {
            return new Answer("Insufficient evidence in the available documents.", sources, job);
        }
        if ("INSUFFICIENT_EVIDENCE".equalsIgnoreCase(
                text == null ? "" : text.strip())) {

            return new Answer(
                    "Insufficient evidence in the available documents.",
                    Map.of(),
                    job
            );
        }
        if (text == null || !LABEL.matcher(text).find()
                || !citations.hasOnlyValidCitations(text, sources.keySet())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Missing or invalid policy citation");
        }
        return new Answer(text.strip(), sources, job);
    }
}
