package travel_plan.feedback.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import travel_plan.feedback.dto.events.EventEnvelope;
import travel_plan.feedback.dto.events.FeedbackDeletedEvent;
import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.repository.OutboxEventRepository;

/**
 * Creates transactional outbox rows for feedback mutations. Callers must invoke
 * these methods inside the same transaction as the business change so both
 * commit or roll back together. The transactional annotation uses the default
 * REQUIRED propagation, joining the caller's transaction.
 */
@Service
@RequiredArgsConstructor
public class FeedbackEventOutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent enqueueFeedbackCreated(UUID feedbackId, Object event) {
        if (feedbackId == null) {
            throw new IllegalArgumentException("Feedback id is required for an outbox event");
        }
        if (!(event instanceof EventEnvelope envelope)) {
            throw new IllegalArgumentException(
                    "Feedback event must implement EventEnvelope and carry eventId/eventType/occurredAt");
        }
        if (envelope.eventId() == null) {
            throw new IllegalArgumentException("Feedback event id is required");
        }
        if (envelope.occurredAt() == null) {
            throw new IllegalArgumentException("Feedback event occurredAt is required");
        }
        return enqueue(
                fanOutId(feedbackId),
                envelope.eventId(),
                envelope.eventType(),
                event,
                envelope.occurredAt());
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public OutboxEvent enqueueFeedbackDeleted(FeedbackDeletedEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("Feedback delete event is required");
        }
        if (event.feedbackId() == null) {
            throw new IllegalArgumentException("Feedback id is required for a delete outbox event");
        }
        if (event.travelId() == null || isBlank(event.travelerId())) {
            throw new IllegalArgumentException(
                    "Feedback delete event requires travelId and travelerId");
        }
        if (event.eventId() == null) {
            throw new IllegalArgumentException("Feedback delete event id is required");
        }
        if (event.occurredAt() == null) {
            throw new IllegalArgumentException("Feedback delete event occurredAt is required");
        }
        return enqueue(
                event.feedbackId(),
                event.eventId(),
                event.eventType(),
                event,
                event.occurredAt());
    }

    private static UUID fanOutId(UUID feedbackId) {
        return feedbackId;
    }

    private OutboxEvent enqueue(
            UUID aggregateId,
            UUID eventId,
            String eventType,
            Object event,
            Instant occurredAt) {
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

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
