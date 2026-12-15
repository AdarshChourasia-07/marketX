package com.marketx.common.events;

import com.fasterxml.jackson.databind.JsonNode;

/** A parsed event envelope received from Kafka. */
public record IncomingEvent(String eventId, String eventType, JsonNode data) {
}
