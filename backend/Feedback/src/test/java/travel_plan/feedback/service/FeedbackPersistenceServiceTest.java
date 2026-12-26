package travel_plan.feedback.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import travel_plan.feedback.dto.events.FeedbackCreatedEvent;
import travel_plan.feedback.dto.events.FeedbackDeletedEvent;
import travel_plan.feedback.model.Feedback;
import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.repository.FeedbackRepository;

class FeedbackPersistenceServiceTest {

    private final Instant now = Instant.parse("2026-06-15T12:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
    private final FeedbackEventOutboxService outboxService = mock(FeedbackEventOutboxService.class);
    private final FeedbackPersistenceService service =
            new FeedbackPersistenceService(feedbackRepository, outboxService, clock);

    @Test
    void createPersistsFeedbackThenStoresEventWithSameIdentifiers() {
        Feedback feedback = new Feedback();
        feedback.setTravelId(UUID.randomUUID());
        feedback.setSubscriptionId(UUID.randomUUID());
        feedback.setTravelerId("traveler-1");
        feedback.setRating(5);
        feedback.setComment("Great");
        when(feedbackRepository.save(any(Feedback.class))).thenAnswer(invocation -> {
            Feedback saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        Feedback saved = service.createWithEvent(feedback);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueueFeedbackCreated(
                org.mockito.ArgumentMatchers.eq(saved.getId()), eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isInstanceOf(FeedbackCreatedEvent.class);
        FeedbackCreatedEvent event = (FeedbackCreatedEvent) eventCaptor.getValue();
        assertThat(event.eventId()).isNotNull();
        assertThat(event.eventType()).isEqualTo(OutboxEvent.EVENT_TYPE_FEEDBACK_CREATED);
        assertThat(event.occurredAt()).isEqualTo(now);
        assertThat(event.feedbackId()).isEqualTo(saved.getId());
        assertThat(event.travelId()).isEqualTo(saved.getTravelId());
        assertThat(event.travelerId()).isEqualTo("traveler-1");
        assertThat(event.rating()).isEqualTo(5);
    }

    @Test
    void deleteLoadsFeedbackStoresCompleteEventThenDeletesEntity() {
        UUID feedbackId = UUID.randomUUID();
        Feedback feedback = new Feedback();
        feedback.setId(feedbackId);
        feedback.setTravelId(UUID.randomUUID());
        feedback.setSubscriptionId(UUID.randomUUID());
        feedback.setTravelerId("traveler-1");
        when(feedbackRepository.findById(feedbackId)).thenReturn(Optional.of(feedback));

        service.deleteWithEvent(feedbackId);

        ArgumentCaptor<FeedbackDeletedEvent> eventCaptor =
                ArgumentCaptor.forClass(FeedbackDeletedEvent.class);
        InOrder order = inOrder(feedbackRepository, outboxService);
        order.verify(feedbackRepository).findById(feedbackId);
        order.verify(outboxService).enqueueFeedbackDeleted(eventCaptor.capture());
        order.verify(feedbackRepository).delete(feedback);

        FeedbackDeletedEvent event = eventCaptor.getValue();
        assertThat(event.eventId()).isNotNull();
        assertThat(event.eventType()).isEqualTo(OutboxEvent.EVENT_TYPE_FEEDBACK_DELETED);
        assertThat(event.occurredAt()).isEqualTo(now);
        assertThat(event.feedbackId()).isEqualTo(feedbackId);
        assertThat(event.travelId()).isEqualTo(feedback.getTravelId());
        assertThat(event.travelerId()).isEqualTo("traveler-1");
    }

    @Test
    void deleteMissingFeedbackThrowsNotFoundWithoutEnqueueing() {
        UUID feedbackId = UUID.randomUUID();
        when(feedbackRepository.findById(feedbackId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteWithEvent(feedbackId))
                .isInstanceOf(ResponseStatusException.class)
                .extracting("statusCode").isEqualTo(HttpStatus.NOT_FOUND);
    }
}
