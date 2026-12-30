package com.example.ai.service;

import com.example.ai.dto.DocumentIngestionResponse;
import com.example.ai.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
@RequiredArgsConstructor
public class IngestionJobs {
    static final String INPUT = "rag.ingest.v1", RETRY = "rag.ingest.retry.v1", DLT = "rag.ingest.dlt.v1";
    private final JdbcTemplate db;

    @Transactional
    public DocumentIngestionResponse enqueue(UserContext user, String doc, String name, byte[] pdf) {
        UUID job = UUID.randomUUID(), event = UUID.randomUUID();
        int inserted = db.update("""
                INSERT INTO ingestion_job(id,tenant,department,requested_by,document_id,filename,pdf,state,event_id)
                VALUES (?,?,?,?,?,?,?,'PENDING',?) ON CONFLICT DO NOTHING
                """, job,user.tenantId(),user.department(),user.userId(),doc,name,pdf,event);
        if (inserted == 1) queue(job,event,INPUT,0);
        else {
            var ids = db.queryForList("""
                    SELECT id FROM ingestion_job WHERE tenant=? AND department=? AND document_id=?
                    AND state <> 'FAILED'
                    """, UUID.class,user.tenantId(),user.department(),doc);
            if (ids.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Retry upload");
            job = ids.getFirst();
        }
        return status(job,user);
    }

    public DocumentIngestionResponse status(UUID id, UserContext user) {
        return db.query("""
                SELECT document_id,filename,state,attempts,chunks FROM ingestion_job
                WHERE id=? AND tenant=? AND department=?
                """, (rs,n) -> new DocumentIngestionResponse(id,rs.getString(1),rs.getString(2),
                rs.getString(3),rs.getInt(4),rs.getInt(5)), id,user.tenantId(),user.department())
                .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    record Work(UUID id, UUID worker, int attempt, String document, String name, byte[] pdf, UserContext user) {}

    Optional<Work> claim(UUID event, String topic) {
        UUID worker = UUID.randomUUID();
        return db.query("""
                UPDATE ingestion_job j SET state='PROCESSING',worker=?,attempts=attempts+1,
                    lease_until=now()+interval '5 minutes'
                FROM ingestion_outbox o WHERE o.id=? AND j.event_id=o.id AND j.id=o.job_id
                    AND o.topic=? AND o.available_at<=now() AND j.state IN ('PENDING','RETRYING')
                RETURNING j.*
                """, (rs,i) -> new Work(rs.getObject("id",UUID.class),worker,rs.getInt("attempts"),
                rs.getString("document_id"),rs.getString("filename"),rs.getBytes("pdf"),
                new UserContext(rs.getString("requested_by"),rs.getString("tenant"),
                        rs.getString("department"),Set.of())),worker,event,topic).stream().findFirst();
    }

    boolean renew(Work work) {
        return db.update("UPDATE ingestion_job SET lease_until=now()+interval '5 minutes' WHERE id=? AND worker=?",
                work.id(),work.worker()) == 1;
    }

    @Transactional
    public void failed(UUID id, UUID worker, int attempt, boolean permanent) {
        boolean dead = permanent || attempt >= 3;
        UUID next = UUID.randomUUID();
        if (db.update("""
                UPDATE ingestion_job SET state=?,event_id=?,worker=NULL,lease_until=NULL,
                    pdf=CASE WHEN ? THEN NULL ELSE pdf END WHERE id=? AND worker=?
                """,dead?"FAILED":"RETRYING",next,dead,id,worker) == 1) {
            queue(id,next,dead?DLT:RETRY,dead?0:attempt*10);
        }
    }

    @Transactional
    public void recover() {
        var stale = db.queryForList("""
                SELECT id,worker,attempts FROM ingestion_job WHERE state='PROCESSING' AND lease_until<now()
                LIMIT 20 FOR UPDATE SKIP LOCKED
                """);
        stale.forEach(row -> failed((UUID)row.get("id"),(UUID)row.get("worker"),(int)row.get("attempts"),false));
    }

    private void queue(UUID job, UUID event, String topic, int seconds) {
        db.update("""
                INSERT INTO ingestion_outbox(id,job_id,topic,available_at)
                VALUES (?,?,?,now()+? * interval '1 second')
                """, event,job,topic,seconds);
    }
}
