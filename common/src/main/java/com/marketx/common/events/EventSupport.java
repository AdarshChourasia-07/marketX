package com.marketx.common.events;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Helpers for Kafka consumers: parse the envelope and make handling idempotent. */
@Component
public class EventSupport {

    private final ObjectMapper mapper;
    private final ProcessedEventRepository processed;

    public EventSupport(ObjectMapper mapper, ProcessedEventRepository processed) {
        this.mapper = mapper;
        this.processed = processed;
    }

    public IncomingEvent parse(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            return new IncomingEvent(root.path("eventId").asText(), root.path("eventType").asText(), root.path("data"));
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed event: " + e.getMessage(), e);
        }
    }

    /**
     * Records the event as processed. Returns false if it was processed before, in which case
     * the caller must skip it. Call inside the same transaction as the business change.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstTime(IncomingEvent event) {
        if (processed.existsById(event.eventId())) return false;
        ProcessedEvent row = new ProcessedEvent();
        row.setEventId(event.eventId());
        row.setEventType(event.eventType());
        row.setProcessedAt(Instant.now());
        processed.save(row);
        return true;
    }
}
