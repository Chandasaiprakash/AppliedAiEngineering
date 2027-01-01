package com.example.ai.agent.tool;

import com.example.ai.agent.dto.DocumentStatusResult;
import com.example.ai.agent.security.ToolAuthorizationService;
import com.example.ai.service.IngestionJobs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Component
@Slf4j
@RequiredArgsConstructor
public class DocumentTools {
    private final IngestionJobs jobs;
    private final ToolAuthorizationService authorization;

    @Tool(name = "get_document_ingestion_status",
          description = "Check an uploaded document's processing status using the exact job UUID provided by the user.")
    public DocumentStatusResult getDocumentStatus(
            @ToolParam(description = "Ingestion job UUID copied from the question") String jobId,
            ToolContext context) {
        var user = authorization.requireUser(context, "SCOPE_rag.read");
        var request = AgentRequestContext.from(context);
        UUID id;
        try {
            id = UUID.fromString(jobId == null ? "" : jobId);
        } catch (IllegalArgumentException invalid) {
            return request.recordJob(DocumentStatusResult.unavailable("INVALID_JOB_ID"));
        }
        if (!id.toString().equalsIgnoreCase(jobId) || !request.allows(id)) {
            return request.recordJob(DocumentStatusResult.unavailable("INVALID_JOB_ID"));
        }
        log.info("Executing get_document_ingestion_status");
        try {
            var job = jobs.status(id, user);
            return request.recordJob(new DocumentStatusResult(id.toString(), job.fileName(),
                    job.status(), job.attempts(), job.chunkCount()));
        } catch (ResponseStatusException ex) {
            if (ex.getStatusCode().value() != HttpStatus.NOT_FOUND.value()) throw ex;
            return request.recordJob(DocumentStatusResult.unavailable("NOT_FOUND"));
        }
    }
}
