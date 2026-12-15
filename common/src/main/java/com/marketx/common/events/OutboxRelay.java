package com.marketx.common.events;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Publishes NEW outbox rows to Kafka every 500 ms, oldest first. */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxRepository repository;
    private final KafkaTemplate<String, String> kafka;

    public OutboxRelay(OutboxRepository repository, KafkaTemplate<String, String> kafka) {
        this.repository = repository;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelay = 500, initialDelay = 5000)
    @Transactional
    public void relay() {
        List<OutboxEvent> batch = repository.findTop100ByStatusOrderByIdAsc("NEW");
        for (OutboxEvent event : batch) {
            try {
                ProducerRecord<String, String> record =
                        new ProducerRecord<>(event.getTopic(), event.getMessageKey(), event.getPayload());
                record.headers().add("eventType", event.getEventType().getBytes(StandardCharsets.UTF_8));
                kafka.send(record).get(5, TimeUnit.SECONDS);
                event.setStatus("SENT");
                event.setPublishedAt(Instant.now());
            } catch (Exception e) {
                event.setAttempts(event.getAttempts() + 1);
                log.warn("Outbox publish failed for {} (attempt {}): {}", event.getEventId(), event.getAttempts(), e.getMessage());
                break; // keep ordering: retry this one first next time
            }
        }
    }

    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public void purge() {
        int removed = repository.deleteSentBefore(Instant.now().minus(7, ChronoUnit.DAYS));
        if (removed > 0) log.info("Purged {} sent outbox rows", removed);
    }
}
