package travel_plan.feedback.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import travel_plan.feedback.dto.events.FeedbackCreatedEvent;
import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.model.enums.OutboxStatus;
import travel_plan.feedback.repository.OutboxEventRepository;

class FeedbackEventOutboxServiceTest {

    private final Instant now = Instant.parse("2026-01-10T12:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final OutboxEventRepository repository = mock(OutboxEventRepository.class);
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final FeedbackEventOutboxService service = new FeedbackEventOutboxService(
            repository, objectMapper, clock);

    @Test
    void enqueueFeedbackCreatedStoresPendingEvent() {
        UUID feedbackId = UUID.randomUUID();
        when(repository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OutboxEvent outbox = service.enqueueFeedbackCreated(
                feedbackId,
                new FeedbackCreatedEvent(
                        UUID.randomUUID(), "FEEDBACK_CREATED", now,
                        feedbackId, UUID.randomUUID(), UUID.randomUUID(),
                        "traveler-1", 5, "Great"));

        assertThat(outbox.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_FEEDBACK_CREATED);
        assertThat(outbox.getAggregateId()).isEqualTo(feedbackId);
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outbox.getCreatedAt()).isEqualTo(now);
    }

    @Test
    void enqueueFeedbackDeletedStoresPendingEvent() {
        UUID feedbackId = UUID.randomUUID();
        when(repository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OutboxEvent outbox = service.enqueueFeedbackDeleted(feedbackId);

        assertThat(outbox.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_FEEDBACK_DELETED);
        assertThat(outbox.getAggregateId()).isEqualTo(feedbackId);
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outbox.getCreatedAt()).isEqualTo(now);
    }

    @Test
    void rejectsNullFeedbackId() {
        assertThatThrownBy(() -> service.enqueueFeedbackCreated(null, new Object()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.enqueueFeedbackDeleted(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
