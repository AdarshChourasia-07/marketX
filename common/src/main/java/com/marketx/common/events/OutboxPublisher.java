package com.marketx.common.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Call publish(...) inside the same @Transactional method that changes business data.
 * The event is stored in the outbox table and sent to Kafka by {@link OutboxRelay}.
 */
@Component
public class OutboxPublisher {

    private final OutboxRepository repository;
    private final ObjectMapper mapper;
    private final String producer;

    public OutboxPublisher(OutboxRepository repository, ObjectMapper mapper,
                           @Value("${spring.application.name}") String producer) {
        this.repository = repository;
        this.mapper = mapper;
        this.producer = producer;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(String topic, String key, String eventType, Object data) {
        Map<String, Object> envelope = new LinkedHashMap<>();
        String eventId = UUID.randomUUID().toString();
        envelope.put("eventId", eventId);
        envelope.put("eventType", eventType);
        envelope.put("version", 1);
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("correlationId", MDC.get("correlationId"));
        envelope.put("producer", producer);
        envelope.put("data", data);

        OutboxEvent row = new OutboxEvent();
        row.setEventId(eventId);
        row.setTopic(topic);
        row.setMessageKey(key);
        row.setEventType(eventType);
        try {
            row.setPayload(mapper.writeValueAsString(envelope));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise event " + eventType, e);
        }
        row.setCreatedAt(Instant.now());
        repository.save(row);
    }
}
