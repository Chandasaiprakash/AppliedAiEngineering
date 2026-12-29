package com.example.ai.service;

import com.example.ai.dto.DocumentIngestionResponse;
import com.example.ai.security.UserContext;
import com.example.ai.security.TenantDatabaseExecutor;
import static com.example.ai.constants.DocumentMetadata.*;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class DocumentIngestionService {

    private static final long MAX_FILE_SIZE =
            10 * 1024 * 1024;


    private static final String EMBEDDING_MODEL =
            "embeddinggemma";

    private static final String CHUNKING_VERSION =
            "token-400-overlap-60-v1";

    private final VectorStore vectorStore;
    private final TenantDatabaseExecutor tenantDb;

    private final TokenTextSplitter splitter;

    public DocumentIngestionService(
            VectorStore vectorStore,
            TokenTextSplitter splitter, TenantDatabaseExecutor tenantDb) {
        this.tenantDb = tenantDb;

        this.vectorStore = vectorStore;
        this.splitter = splitter;
    }

    public DocumentIngestionResponse ingest(
            MultipartFile file, UserContext user) throws IOException {

        // Only a trusted publisher can attest to a reviewed internal PDF.
        if (!user.authorities().containsAll(Set.of("SCOPE_rag.write", "SCOPE_rag.publish"))) {
            throw new org.springframework.security.access.AccessDeniedException("Publication requires write and publish");
        }
        // 1. Validate uploaded file
        validatePdf(file);

        String fileName = StringUtils.cleanPath(
                Objects.requireNonNull(
                        file.getOriginalFilename()
                )
        );

        byte[] fileBytes = file.getBytes();

        // 2. Generate deterministic document ID
        String documentId = sha256(
                user.tenantId().length() + ":" + user.tenantId() + user.department() + ":" + sha256(fileBytes)
        );

        // 3. Create Spring Resource
        Resource resource = new ByteArrayResource(fileBytes) {

            @Override
            public String getFilename() {
                return fileName;
            }
        };

        // 4. Extract PDF pages
        PagePdfDocumentReader reader =
                new PagePdfDocumentReader(
                        resource,
                        PdfDocumentReaderConfig.builder()
                                .withPagesPerDocument(1)
                                .build()
                );

        List<Document> pages = reader.read();

        if (pages.isEmpty()) {
            throw new IllegalArgumentException(
                    "No pages could be extracted from PDF"
            );
        }

        // 5. Enrich metadata
        List<Document> enrichedPages = new ArrayList<>();

        for (Document page : pages) {

            String text = page.getText();

            if (text == null || text.isBlank()) {
                continue;
            }

            Map<String, Object> metadata =
                    new HashMap<>(page.getMetadata());

            metadata.put(DOCUMENT_ID, documentId);
            metadata.put(TENANT_ID, user.tenantId());
            metadata.put(DEPARTMENT, user.department());
            metadata.put(IS_ACTIVE, true);
            metadata.put(STATUS, "APPROVED");
            metadata.put(CLASSIFICATION, "INTERNAL");
            metadata.put(SOURCE, fileName);
            metadata.put("embedding_model", EMBEDDING_MODEL);
            metadata.put("chunking_version", CHUNKING_VERSION);
            metadata.put("ingested_at", Instant.now().toString());

            enrichedPages.add(
                    new Document(
                            page.getId(),
                            text,
                            metadata
                    )
            );
        }

        if (enrichedPages.isEmpty()) {
            throw new IllegalArgumentException(
                    "PDF contains no extractable text. OCR may be required."
            );
        }

        // 6. Split pages into chunks
        List<Document> chunks =
                splitter.apply(enrichedPages);

        if (chunks.isEmpty()) {
            throw new IllegalArgumentException(
                    "No valid chunks generated from document"
            );
        }

        // 7. Assign stable IDs to chunks
        List<Document> stableChunks =
                assignStableIds(chunks, documentId, fileName);

        // 8. Generate embeddings and store in pgvector
        tenantDb.write(user, () -> vectorStore.add(stableChunks));

        return new DocumentIngestionResponse(
                documentId,
                fileName,
                pages.size(),
                stableChunks.size(),
                "INGESTED"
        );
    }

    private List<Document> assignStableIds(
            List<Document> chunks,
            String documentId,
            String fileName) {

        List<Document> result = new ArrayList<>();

        Map<String, AtomicInteger> pageCounters =
                new HashMap<>();

        for (Document chunk : chunks) {

            Map<String, Object> metadata =
                    new HashMap<>(chunk.getMetadata());

            String pageNumber = String.valueOf(
                    metadata.getOrDefault(
                            "page_number",
                            "unknown"
                    )
            );

            int pageChunkIndex = pageCounters
                    .computeIfAbsent(
                            pageNumber,
                            ignored -> new AtomicInteger()
                    )
                    .getAndIncrement();

            String rawKey =
                    documentId + ":" +
                    CHUNKING_VERSION + ":" +
                    pageNumber + ":" +
                    pageChunkIndex;

            String stableId = UUID.nameUUIDFromBytes(
                    rawKey.getBytes(StandardCharsets.UTF_8)
            ).toString();

            metadata.put(SOURCE, fileName);
            metadata.put("chunk_index", result.size());
            metadata.put("page_chunk_index", pageChunkIndex);

            result.add(
                    new Document(
                            stableId,
                            chunk.getText(),
                            metadata
                    )
            );
        }

        return result;
    }

    private void validatePdf(MultipartFile file)
            throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Uploaded file is empty"
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "PDF exceeds the 10 MB limit"
            );
        }

        String fileName = file.getOriginalFilename();

        if (fileName == null ||
                !fileName.toLowerCase(Locale.ROOT)
                        .endsWith(".pdf")) {

            throw new IllegalArgumentException(
                    "Only PDF files are supported"
            );
        }

        byte[] header = new byte[5];

        try (var input = file.getInputStream()) {

            if (input.read(header) != 5 ||
                    !Arrays.equals(
                            header,
                            "%PDF-".getBytes(StandardCharsets.US_ASCII)
                    )) {

                throw new IllegalArgumentException(
                        "Invalid PDF file signature"
                );
            }
        }
    }

    private String sha256(String value) {

        return sha256(
                value.getBytes(StandardCharsets.UTF_8)
        );
    }

    private String sha256(byte[] data) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(
                    digest.digest(data)
            );

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "SHA-256 algorithm unavailable",
                    ex
            );
        }
    }
}