package travel_plan.feedback.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.model.enums.OutboxStatus;
import travel_plan.feedback.repository.OutboxEventRepository;

/**
 * Creates transactional outbox rows for feedback mutations. Callers must invoke
 * these methods inside the same transaction as the business change so both
 * commit or roll back together.
 */
@Service
@RequiredArgsConstructor
public class FeedbackEventOutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Transactional
    public OutboxEvent enqueueFeedbackCreated(UUID feedbackId, Object event) {
        return enqueue(feedbackId, OutboxEvent.EVENT_TYPE_FEEDBACK_CREATED, event);
    }

    @Transactional
    public OutboxEvent enqueueFeedbackDeleted(UUID feedbackId) {
        if (feedbackId == null) {
            throw new IllegalArgumentException("Feedback id is required for a delete outbox event");
        }
        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        return outboxEventRepository.save(OutboxEvent.pending(
                eventId,
                feedbackId,
                OutboxEvent.EVENT_TYPE_FEEDBACK_DELETED,
                "{\"eventId\":\"" + eventId + "\",\"eventType\":\"FEEDBACK_DELETED\",\"occurredAt\":\"" + occurredAt + "\",\"feedbackId\":\"" + feedbackId + "\"}",
                occurredAt));
    }

    private OutboxEvent enqueue(UUID aggregateId, String eventType, Object event) {
        if (aggregateId == null) {
            throw new IllegalArgumentException("Aggregate id is required for an outbox event");
        }
        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Failed to serialize " + eventType + " event " + eventId, exception);
        }
        return outboxEventRepository.save(OutboxEvent.pending(
                eventId,
                aggregateId,
                eventType,
                payload,
                occurredAt));
    }
}
