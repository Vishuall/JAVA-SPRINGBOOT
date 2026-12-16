package com.trading.backend.market;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Runs an in-process Kafka broker (no Docker needed) and checks that
 * price ticks arrive on market.prices as PriceUpdated events.
 */
@SpringBootTest(properties = {
    "app.kafka.enabled=true",
    "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}"
})
@EmbeddedKafka(partitions = 1, topics = PriceEventPublisher.TOPIC)
class PriceEventPublisherTests {

    @Autowired
    private EmbeddedKafkaBroker broker;

    @Autowired
    private ObjectMapper json;

    @Test
    void publishesPriceUpdatedEventsKeyedBySymbol() throws Exception {
        Map<String, Object> props = KafkaTestUtils.consumerProps("price-test", "true", broker);
        props.put("auto.offset.reset", "earliest");
        props.put("key.deserializer", org.apache.kafka.common.serialization.StringDeserializer.class);

        try (Consumer<String, String> consumer =
                 new DefaultKafkaConsumerFactory<String, String>(props).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, PriceEventPublisher.TOPIC);

            // Ticks arrive every 2 seconds for 5 symbols, so take the first record of a batch.
            ConsumerRecords<String, String> batch = KafkaTestUtils.getRecords(consumer, Duration.ofSeconds(10));
            assertThat(batch.count()).isPositive();
            ConsumerRecord<String, String> record = batch.iterator().next();

            assertThat(record.key()).isIn("AAPL", "MSFT", "GOOGL", "AMZN", "TSLA");

            JsonNode event = json.readTree(record.value());
            assertThat(event.get("eventType").asText()).isEqualTo("PriceUpdated");
            assertThat(event.get("symbol").asText()).isEqualTo(record.key());
            assertThat(event.get("eventId").asText()).isNotBlank();
            assertThat(event.get("price").decimalValue()).isPositive();
        }
    }
}
