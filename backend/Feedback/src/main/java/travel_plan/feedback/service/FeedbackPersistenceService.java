package travel_plan.feedback.service;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import lombok.RequiredArgsConstructor;
import travel_plan.feedback.dto.events.FeedbackCreatedEvent;
import travel_plan.feedback.dto.events.FeedbackDeletedEvent;
import travel_plan.feedback.model.Feedback;
import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.repository.FeedbackRepository;

/**
 * Owns the transactional boundary for Feedback mutations. Validation and
 * external HTTP calls stay in FeedbackService so no database transaction is
 * held open while waiting on the Travel service.
 */
@Service
@RequiredArgsConstructor
public class FeedbackPersistenceService {

    private final FeedbackRepository feedbackRepository;
    private final FeedbackEventOutboxService feedbackEventOutboxService;
    private final Clock clock;

    @Transactional
    public Feedback createWithEvent(Feedback feedback) {
        Feedback saved = feedbackRepository.save(feedback);
        if (saved.getId() == null) {
            throw new IllegalStateException("Feedback id was not generated");
        }

        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        FeedbackCreatedEvent event = new FeedbackCreatedEvent(
                eventId,
                OutboxEvent.EVENT_TYPE_FEEDBACK_CREATED,
                occurredAt,
                saved.getId(),
                saved.getTravelId(),
                saved.getSubscriptionId(),
                saved.getTravelerId(),
                saved.getRating(),
                saved.getComment());
        feedbackEventOutboxService.enqueueFeedbackCreated(saved.getId(), event);
        return saved;
    }

    @Transactional
    public void deleteWithEvent(UUID feedbackId) {
        Feedback feedback = feedbackRepository.findById(feedbackId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Feedback not found"));

        UUID eventId = UUID.randomUUID();
        Instant occurredAt = clock.instant();
        FeedbackDeletedEvent event = new FeedbackDeletedEvent(
                eventId,
                OutboxEvent.EVENT_TYPE_FEEDBACK_DELETED,
                occurredAt,
                feedback.getId(),
                feedback.getTravelId(),
                feedback.getSubscriptionId(),
                feedback.getTravelerId());
        feedbackEventOutboxService.enqueueFeedbackDeleted(event);
        feedbackRepository.delete(feedback);
    }
}
