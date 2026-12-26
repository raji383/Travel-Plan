package travel_plan.feedback.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.model.enums.OutboxStatus;
import travel_plan.feedback.repository.OutboxEventRepository;

@Service
public class FeedbackOutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(FeedbackOutboxPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;
    private final String topic;
    private final int batchSize;
    private final long sendTimeoutMs;
    private final long maxBackoffSeconds;

    public FeedbackOutboxPublisher(
            OutboxEventRepository outboxEventRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            Clock clock,
            @Value("${feedback.kafka.topic:feedback-events}") String topic,
            @Value("${feedback.kafka.batch-size:50}") int batchSize,
            @Value("${feedback.kafka.send-timeout-ms:10000}") long sendTimeoutMs,
            @Value("${feedback.kafka.max-backoff-seconds:60}") long maxBackoffSeconds) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
        this.topic = topic;
        this.batchSize = Math.max(1, batchSize);
        this.sendTimeoutMs = Math.max(1, sendTimeoutMs);
        this.maxBackoffSeconds = Math.max(1, maxBackoffSeconds);
    }

    @Transactional
    public int publishPending() {
        Instant now = clock.instant();
        List<OutboxEvent> events = outboxEventRepository.findDueForUpdate(
                OutboxStatus.PENDING,
                now,
                PageRequest.of(0, batchSize)).getContent();

        int published = 0;
        for (OutboxEvent event : events) {
            try {
                kafkaTemplate.send(topic, event.getAggregateId().toString(), event.getPayload())
                        .get(sendTimeoutMs, TimeUnit.MILLISECONDS);
                event.markPublished(clock.instant());
                outboxEventRepository.save(event);
                published++;
                log.info("Published feedback outbox event {} ({}) for feedback {}",
                        event.getEventId(), event.getEventType(), event.getAggregateId());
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
                log.error("Failed to publish feedback outbox event {} ({}) for feedback {} (attempt {}); "
                                + "will retry after {}",
                        event.getEventId(), event.getEventType(), event.getAggregateId(),
                        event.getAttempts(), nextAttemptAt, exception);
            }
        }
        return published;
    }

    private long backoffSeconds(int attempt) {
        long exponential = 1L << Math.min(Math.max(attempt - 1, 0), 20);
        return Math.min(maxBackoffSeconds, Math.max(1, exponential));
    }
}
