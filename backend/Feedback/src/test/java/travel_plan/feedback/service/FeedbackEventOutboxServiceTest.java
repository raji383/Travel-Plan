package travel_plan.feedback.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import travel_plan.feedback.dto.events.FeedbackCreatedEvent;
import travel_plan.feedback.dto.events.FeedbackDeletedEvent;
import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.model.enums.OutboxStatus;
import travel_plan.feedback.repository.OutboxEventRepository;

class FeedbackEventOutboxServiceTest {

    private final Instant now = Instant.parse("2026-01-10T12:00:00Z");
    private final OutboxEventRepository repository = mock(OutboxEventRepository.class);
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final FeedbackEventOutboxService service = new FeedbackEventOutboxService(
            repository, objectMapper);

    @Test
    void enqueueFeedbackCreatedStoresPendingEventWithMatchingEnvelopeId() throws Exception {
        UUID feedbackId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        when(repository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OutboxEvent outbox = service.enqueueFeedbackCreated(
                feedbackId,
                new FeedbackCreatedEvent(
                        eventId, "FEEDBACK_CREATED", now,
                        feedbackId, UUID.randomUUID(), UUID.randomUUID(),
                        "traveler-1", 5, "Great"));

        assertThat(outbox.getEventId()).isEqualTo(eventId);
        assertThat(outbox.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_FEEDBACK_CREATED);
        assertThat(outbox.getAggregateId()).isEqualTo(feedbackId);
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outbox.getCreatedAt()).isEqualTo(now);

        FeedbackCreatedEvent payload = objectMapper.readValue(
                outbox.getPayload(), FeedbackCreatedEvent.class);
        assertThat(payload.eventId()).isEqualTo(eventId);
        assertThat(payload.occurredAt()).isEqualTo(now);
        assertThat(payload.feedbackId()).isEqualTo(feedbackId);
    }

    @Test
    void enqueueFeedbackDeletedStoresCompletePayloadViaObjectMapper() throws Exception {
        UUID feedbackId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        when(repository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OutboxEvent outbox = service.enqueueFeedbackDeleted(new FeedbackDeletedEvent(
                eventId, "FEEDBACK_DELETED", now,
                feedbackId, travelId, UUID.randomUUID(), "traveler-1"));

        assertThat(outbox.getEventId()).isEqualTo(eventId);
        assertThat(outbox.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_FEEDBACK_DELETED);
        assertThat(outbox.getAggregateId()).isEqualTo(feedbackId);
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outbox.getCreatedAt()).isEqualTo(now);

        FeedbackDeletedEvent payload = objectMapper.readValue(
                outbox.getPayload(), FeedbackDeletedEvent.class);
        assertThat(payload.eventId()).isEqualTo(eventId);
        assertThat(payload.feedbackId()).isEqualTo(feedbackId);
        assertThat(payload.travelId()).isEqualTo(travelId);
        assertThat(payload.travelerId()).isEqualTo("traveler-1");
        assertThat(payload.occurredAt()).isEqualTo(now);
    }

    @Test
    void rejectsMissingEnvelopeAndDeleteIdentityFields() {
        assertThatThrownBy(() -> service.enqueueFeedbackCreated(null, new Object()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.enqueueFeedbackDeleted(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.enqueueFeedbackDeleted(new FeedbackDeletedEvent(
                UUID.randomUUID(), "FEEDBACK_DELETED", now,
                UUID.randomUUID(), null, null, "traveler-1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("travelId");
    }
}
