package com.example.ai;

import com.example.ai.security.UserContext;
import com.example.ai.service.DocumentIngestionService;
import com.example.ai.service.IngestionJobs;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.junit.jupiter.api.*;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.*;

@Tag("integration")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="RAG_TEST_URL", matches=".+")
@EmbeddedKafka(partitions=1, bootstrapServersProperty="spring.kafka.bootstrap-servers")
@SpringBootTest(properties={"app.ingestion.poll-ms=250","spring.datasource.url=${RAG_TEST_URL}"})
class AiTestIntegrationApplicationTests {
    @Autowired DocumentIngestionService service;
    @Autowired IngestionJobs jobs;
    @Autowired JdbcTemplate db;
    @MockitoBean EmbeddingModel embeddings;
    @MockitoBean TokenTextSplitter splitter;
    final UserContext user = new UserContext("reader",UUID.randomUUID().toString(),"PAYMENTS",
            Set.of("SCOPE_rag.write","SCOPE_rag.publish"));

    @BeforeEach void setup() {
        when(splitter.apply(anyList())).thenAnswer(call -> call.getArgument(0));
    }

    @Test void roundTrip() throws Exception {
        float[] vector = new float[768];
        vector[0]=1;
        when(embeddings.embed(anyList())).thenReturn(List.of(vector));
        var pdf = file();
        var job = service.ingest(pdf,user);
        assertThat(service.ingest(pdf,user).jobId()).isEqualTo(job.jobId());
        assertThatThrownBy(() -> jobs.status(job.jobId(),new UserContext("other","B","PAYMENTS",Set.of())))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        await().atMost(40,TimeUnit.SECONDS).untilAsserted(() ->
                assertThat(jobs.status(job.jobId(),user).status()).isEqualTo("COMPLETED"));
        assertThat(count(job.documentId())).isEqualTo(1);
        assertThat(service.ingest(pdf,user).status()).isEqualTo("COMPLETED");
        verify(embeddings,times(1)).embed(anyList());
    }

    @Test void failedEmbeddingRetriedThenDeadLettered() throws Exception {
        when(embeddings.embed(anyList())).thenThrow(new IllegalStateException("Ollama unavailable"));
        var job = service.ingest(file(),user);
        await().atMost(45,TimeUnit.SECONDS).untilAsserted(() -> {
            db.update("UPDATE ingestion_outbox SET available_at=now() WHERE job_id=? AND sent_at IS NULL",
                    job.jobId());
            assertThat(db.queryForObject("""
                    SELECT count(*) FROM ingestion_outbox WHERE job_id=? AND topic='rag.ingest.dlt.v1'
                    AND sent_at IS NOT NULL
                    """,Integer.class,job.jobId())).isOne();
        });
        var result = jobs.status(job.jobId(),user);
        assertThat(result.status()).isEqualTo("FAILED");
        assertThat(result.attempts()).isEqualTo(3);
        assertThat(count(job.documentId())).isZero();
    }

    private int count(String doc) {
        return db.queryForObject("SELECT count(*) FROM vector_store WHERE metadata->>'document_id'=?",
                Integer.class, doc);
    }

    private MockMultipartFile file() throws Exception {
        try (var pdf=new PDDocument(); var out=new ByteArrayOutputStream()) {
            var page=new PDPage();
            pdf.addPage(page);
            try (var text=new PDPageContentStream(pdf,page)) {
                text.beginText();
                text.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA),12);
                text.newLineAtOffset(30,700);
                text.showText("The reversal deadline is five days.");
                text.endText();
            }
            pdf.save(out);
            return new MockMultipartFile("file","policy.pdf","application/pdf",out.toByteArray());
        }
    }
}
