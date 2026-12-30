package com.example.ai.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import static com.example.ai.service.IngestionJobs.*;

@Configuration(proxyBeanMethods=false)
@EnableScheduling
@RequiredArgsConstructor
@Slf4j
public class IngestionKafka {
    private final JdbcTemplate db;
    private final IngestionJobs jobs;
    private final IngestionWorker worker;
    private final KafkaTemplate<String,String> kafka;

    @Bean
    static KafkaAdmin.NewTopics ingestionTopics() {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name(INPUT).partitions(1).replicas(1).build(),
                TopicBuilder.name(RETRY).partitions(1).replicas(1).build(),
                TopicBuilder.name(DLT).partitions(1).replicas(1).build());
    }

    @Scheduled(fixedDelayString="${app.ingestion.poll-ms:2000}")
    public void publish() {
        jobs.recover();
        var events = db.queryForList("""
                SELECT id,job_id,topic FROM ingestion_outbox WHERE sent_at IS NULL
                AND available_at<=now() ORDER BY available_at LIMIT 20
                """);
        for (var event:events) {
            try {
                kafka.send((String)event.get("topic"),event.get("job_id").toString(),
                        event.get("id").toString()).get(10,TimeUnit.SECONDS);
                db.update("UPDATE ingestion_outbox SET sent_at=now() WHERE id=?",event.get("id"));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception unavailable) {
                log.warn("Outbox {} pending ({})",event.get("id"),unavailable.getClass().getSimpleName());
                return;
            }
        }
    }

    @KafkaListener(topics={INPUT,RETRY}, groupId="rag-indexer-v1")
    public void consume(ConsumerRecord<String,String> record) {
        worker.process(UUID.fromString(record.value()),record.topic());
    }
}
