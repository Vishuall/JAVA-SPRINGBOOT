package com.trading.backend.market;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Publishes every price tick to the market.prices topic as a PriceUpdated event.
 * Keyed by symbol, so each symbol's prices stay in order within a partition.
 * Only active when app.kafka.enabled=true.
 */
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
class PriceEventPublisher {

    static final String TOPIC = "market.prices";

    /** Event envelope, matching the conventions in docs/architecture.md. */
    record PriceUpdated(
        String eventId,
        String eventType,
        Instant occurredAt,
        int version,
        String symbol,
        BigDecimal price) { }

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper json;

    PriceEventPublisher(KafkaTemplate<String, String> kafka, ObjectMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    @EventListener
    void on(PriceTick tick) {
        PriceUpdated event = new PriceUpdated(
            UUID.randomUUID().toString(), "PriceUpdated", Instant.now(), 1, tick.symbol(), tick.price());
        try {
            kafka.send(TOPIC, tick.symbol(), json.writeValueAsString(event));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize PriceUpdated", e);
        }
    }
}
