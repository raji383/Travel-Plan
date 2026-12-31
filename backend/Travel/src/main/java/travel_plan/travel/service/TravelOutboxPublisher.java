package travel_plan.travel.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.enums.OutboxStatus;
import travel_plan.travel.repository.OutboxEventRepository;

/**
 * Publishes committed outbox rows to Kafka. Travel events go to the configured
 * travel topic and subscription lifecycle events go to the configured
 * subscription topic. Each row is sent with its aggregate id as message key,
 * then marked PUBLISHED. Failed sends stay PENDING with a retry backoff so they
 * are picked up again by the next poll or after restart.
 */
@Service
public class TravelOutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(TravelOutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;
    private final String travelTopic;
    private final String subscriptionTopic;
    private final String searchIndexTopic;
    private final int batchSize;
    private final long sendTimeoutMs;
    private final long maxBackoffSeconds;

    public TravelOutboxPublisher(
            OutboxEventRepository outboxEventRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            Clock clock,
            String travelTopic,
            int batchSize,
            long sendTimeoutMs,
            long maxBackoffSeconds) {
        this(
                outboxEventRepository,
                kafkaTemplate,
                clock,
                travelTopic,
                "subscription-events",
                "travel-index-events",
                batchSize,
                sendTimeoutMs,
                maxBackoffSeconds);
    }

    public TravelOutboxPublisher(
            OutboxEventRepository outboxEventRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            Clock clock,
            String travelTopic,
            String subscriptionTopic,
            int batchSize,
            long sendTimeoutMs,
            long maxBackoffSeconds) {
        this(outboxEventRepository, kafkaTemplate, clock, travelTopic, subscriptionTopic,
                "travel-index-events", batchSize, sendTimeoutMs, maxBackoffSeconds);
    }

    @Autowired
    public TravelOutboxPublisher(
            OutboxEventRepository outboxEventRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            Clock clock,
            @Value("${travel.recommendation-outbox.topic:travel-events}") String travelTopic,
            @Value("${travel.recommendation-outbox.subscription-topic:subscription-events}")
            String subscriptionTopic,
            @Value("${travel.recommendation-outbox.search-index-topic:travel-index-events}")
            String searchIndexTopic,
            @Value("${travel.recommendation-outbox.batch-size:50}") int batchSize,
            @Value("${travel.recommendation-outbox.send-timeout-ms:10000}") long sendTimeoutMs,
            @Value("${travel.recommendation-outbox.max-backoff-seconds:60}") long maxBackoffSeconds) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
        this.travelTopic = travelTopic;
        this.subscriptionTopic = subscriptionTopic;
        this.searchIndexTopic = searchIndexTopic;
        this.batchSize = Math.max(1, batchSize);
        this.sendTimeoutMs = Math.max(1, sendTimeoutMs);
        this.maxBackoffSeconds = Math.max(1, maxBackoffSeconds);
    }

    @Transactional
    public int publishPending() {
        Instant now = clock.instant();
        List<OutboxEvent> events = outboxEventRepository.findDueForUpdate(
                OutboxStatus.PENDING.name(),
                now,
                batchSize);

        // Validate every routing target before sending anything. An unknown
        // event type is a programming/configuration error and must fail loudly
        // instead of being published to the travel topic.
        List<String> topics = events.stream().map(this::resolveTopic).toList();

        int published = 0;
        for (int i = 0; i < events.size(); i++) {
            OutboxEvent event = events.get(i);
            String topic = topics.get(i);
            try {
                kafkaTemplate.send(topic, event.getAggregateId().toString(), event.getPayload())
                        .get(sendTimeoutMs, TimeUnit.MILLISECONDS);
                event.markPublished(clock.instant());
                outboxEventRepository.save(event);
                published++;
                log.info("Published outbox event {} ({}) for aggregate {} to topic {}",
                        event.getEventId(), event.getEventType(),
                        event.getAggregateId(), topic);
            } catch (Exception exception) {
                if (exception instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                Throwable cause = exception instanceof ExecutionException
                        && exception.getCause() != null
                        ? exception.getCause()
                        : exception;
                Instant nextAttemptAt = clock.instant()
                        .plusSeconds(backoffSeconds(event.getAttempts() + 1));
                event.recordFailure(cause.getClass().getSimpleName() + ": " + cause.getMessage(),
                        nextAttemptAt);
                outboxEventRepository.save(event);
                log.error("Failed to publish outbox event {} ({}) for aggregate {} to topic {} (attempt {}); "
                                + "will retry after {}",
                        event.getEventId(), event.getEventType(), event.getAggregateId(), topic,
                        event.getAttempts(), nextAttemptAt, exception);
            }
        }
        return published;
    }

    String resolveTopic(OutboxEvent event) {
        String eventType = event == null ? null : event.getEventType();
        if (eventType == null) {
            throw new IllegalStateException("Outbox event is missing an event type");
        }
        return switch (eventType) {
            case OutboxEvent.EVENT_TYPE_UPSERTED,
                    OutboxEvent.EVENT_TYPE_DELETED -> travelTopic;
            case OutboxEvent.EVENT_TYPE_INDEX_UPSERTED,
                    OutboxEvent.EVENT_TYPE_INDEX_DELETED -> searchIndexTopic;
            case OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED,
                    OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CONFIRMED,
                    OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CANCELLED,
                    OutboxEvent.EVENT_TYPE_SUBSCRIPTION_EXPIRED -> subscriptionTopic;
            default -> throw new IllegalStateException(
                    "Unsupported travel outbox event type: " + eventType);
        };
    }

    private long backoffSeconds(int attempt) {
        long exponential = 1L << Math.min(Math.max(attempt - 1, 0), 20);
        return Math.min(maxBackoffSeconds, Math.max(1, exponential));
    }
}
