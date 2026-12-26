package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.enums.OutboxStatus;
import travel_plan.travel.repository.OutboxEventRepository;

@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "INTERNAL_TOKEN=test-internal-token",
        "travel.payment-release-outbox.enabled=false",
        "travel.recommendation-outbox.enabled=false",
        "travel.recommendation-outbox.backfill-enabled=false"
})
@EmbeddedKafka(partitions = 1, topics = "travel-events")
class TravelOutboxKafkaIntegrationTest {

    @Autowired
    private OutboxEventRepository outboxEventRepository;
    @Autowired
    private TravelOutboxPublisher publisher;
    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;

    @BeforeEach
    void clean() {
        outboxEventRepository.deleteAll();
    }

    @Test
    void publishesOutboxEventToKafkaWithTravelIdAsKey() {
        UUID eventId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();
        String payload = "{\"eventId\":\"" + eventId + "\","
                + "\"eventType\":\"TRAVEL_UPSERTED\","
                + "\"travelId\":\"" + travelId + "\"}";
        OutboxEvent event = OutboxEvent.pending(
                eventId, travelId, OutboxEvent.EVENT_TYPE_UPSERTED, payload, Instant.now());
        outboxEventRepository.saveAndFlush(event);

        int published = publisher.publishPending();

        assertThat(published).isEqualTo(1);
        OutboxEvent reloaded = outboxEventRepository.findById(event.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(reloaded.getPublishedAt()).isNotNull();

        Map<String, Object> props = KafkaTestUtils.consumerProps(
                "travel-outbox-kafka-test-" + UUID.randomUUID(), "false", embeddedKafkaBroker);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                "org.apache.kafka.common.serialization.StringDeserializer");
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                "org.apache.kafka.common.serialization.StringDeserializer");
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of("travel-events"));
            ConsumerRecord<String, String> record = KafkaTestUtils.getSingleRecord(
                    consumer, "travel-events", Duration.ofSeconds(15));

            assertThat(record.key()).isEqualTo(travelId.toString());
            assertThat(record.value()).isEqualTo(payload);
        }
    }
}
