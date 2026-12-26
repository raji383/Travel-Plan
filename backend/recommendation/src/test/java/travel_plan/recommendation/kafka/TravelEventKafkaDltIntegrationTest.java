package travel_plan.recommendation.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.AbstractMessageListenerContainer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import com.fasterxml.jackson.databind.ObjectMapper;

import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
import travel_plan.recommendation.service.TravelGraphService;

@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.group-id=recommendation-kafka-test-${random.uuid}",
        "recommendation.travel-topic=travel-events",
        "recommendation.travel-dlt-topic=travel-events-dlt",
        "recommendation.subscription-topic=subscription-events",
        "recommendation.subscription-dlt-topic=subscription-events-dlt",
        "recommendation.feedback-topic=feedback-events",
        "recommendation.feedback-dlt-topic=feedback-events-dlt",
        "recommendation.kafka-retry-attempts=2",
        "recommendation.kafka-retry-interval-ms=50",
        "eureka.client.enabled=false",
        "neo4j.uri=bolt://localhost:7687",
        "neo4j.username=neo4j",
        "neo4j.password=test"
})
@EmbeddedKafka(partitions = 1, topics = {
        "travel-events", "travel-events-dlt",
        "subscription-events", "subscription-events-dlt",
        "feedback-events", "feedback-events-dlt"})
class TravelEventKafkaDltIntegrationTest {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private EmbeddedKafkaBroker embeddedKafkaBroker;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private KafkaListenerEndpointRegistry registry;
    @Autowired
    private DefaultErrorHandler errorHandler;

    @MockBean
    private TravelGraphService travelGraphService;

    @Test
    void malformedEventIsRoutedDirectlyToDeadLetterTopic() throws Exception {
        String key = "malformed-" + UUID.randomUUID();
        kafkaTemplate.send("travel-events", key, "not-json").get();

        ConsumerRecord<String, String> dead = awaitRecord("travel-events-dlt", key);

        assertThat(dead.value()).isEqualTo("not-json");
        verify(travelGraphService, never()).upsertTravel(any());
        verify(travelGraphService, never()).deleteTravel(any());
    }

    @Test
    void transientGraphFailureIsRetriedThenRoutedToDeadLetterTopic() throws Exception {
        doThrow(new RuntimeException("neo4j unavailable"))
                .when(travelGraphService).upsertTravel(any());
        UUID travelId = UUID.randomUUID();
        String key = travelId.toString();
        TravelUpsertedEvent event = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", Instant.now(), travelId,
                "Atlas Tour", "PUBLISHED",
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 5),
                new BigDecimal("90.00"), "MAD", 5L,
                List.of(new TravelUpsertedEvent.DestinationData(
                        "Rabat", "Morocco", 0, List.of())),
                List.of("FLIGHT"));

        kafkaTemplate.send("travel-events", key, objectMapper.writeValueAsString(event)).get();

        ConsumerRecord<String, String> dead = awaitRecord("travel-events-dlt", key);

        assertThat(dead.value()).contains("\"eventType\":\"TRAVEL_UPSERTED\"");
        assertThat(dead.value()).contains(travelId.toString());
        verify(travelGraphService, timeout(5000).atLeast(2)).upsertTravel(any());
    }


    @Test
    void subscriptionMalformedEventIsRoutedToSubscriptionDeadLetterTopic() throws Exception {
        String key = "subscription-malformed-" + UUID.randomUUID();
        kafkaTemplate.send("subscription-events", key, "not-json").get();

        ConsumerRecord<String, String> dead = awaitRecord("subscription-events-dlt", key);

        assertThat(dead.value()).isEqualTo("not-json");
        verify(travelGraphService, never()).handleSubscriptionCreated(any(), any(), any(), any(), any());
        verify(travelGraphService, never()).handleSubscriptionConfirmed(
                any(), any(), any(), any(), any());
        verify(travelGraphService, never()).handleSubscriptionCancelled(any(), any(), any(), any(), any());
        verify(travelGraphService, never()).handleSubscriptionExpired(any(), any(), any(), any(), any());
    }

    @Test
    void feedbackInvalidRatingIsRoutedToFeedbackDeadLetterTopic() throws Exception {
        String key = "feedback-invalid-" + UUID.randomUUID();
        UUID feedbackId = UUID.randomUUID();
        String payload = """
                {
                  "eventId": "%s",
                  "eventType": "FEEDBACK_CREATED",
                  "occurredAt": "%s",
                  "feedbackId": "%s",
                  "travelId": "%s",
                  "travelerId": "traveler-1",
                  "rating": 6
                }
                """.formatted(UUID.randomUUID(), Instant.now(), feedbackId, UUID.randomUUID());
        kafkaTemplate.send("feedback-events", key, payload).get();

        ConsumerRecord<String, String> dead = awaitRecord("feedback-events-dlt", key);

        assertThat(dead.value()).contains(feedbackId.toString()).contains("\"rating\": 6");
        verify(travelGraphService, never()).rateTravel(
                any(), any(), any(), any(), anyInt(), any());
        verify(travelGraphService, never()).unrateTravel(any(), any(), any(), any(), any());
    }

    @Test
    void attachesConfiguredErrorHandlerToEveryListenerContainer() {
        var containers = registry.getListenerContainers();
        assertThat(containers).hasSize(3);
        assertThat(containers)
                .allSatisfy(container -> {
                    assertThat(container)
                            .isInstanceOf(AbstractMessageListenerContainer.class);
                    assertThat(((AbstractMessageListenerContainer<?, ?>) container)
                            .getCommonErrorHandler())
                            .isSameAs(errorHandler);
                });
    }

    private ConsumerRecord<String, String> awaitRecord(String topic, String key) {
        Map<String, Object> props = KafkaTestUtils.consumerProps(
                "recommendation-dlt-test-" + UUID.randomUUID(), "false", embeddedKafkaBroker);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                "org.apache.kafka.common.serialization.StringDeserializer");
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                "org.apache.kafka.common.serialization.StringDeserializer");
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of(topic));
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (System.nanoTime() < deadline) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(250));
                for (ConsumerRecord<String, String> record : records) {
                    if (key.equals(record.key())) {
                        return record;
                    }
                }
            }
        }
        throw new AssertionError("No record with key " + key + " arrived on topic " + topic);
    }
}
