package travel_plan.feedback.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.model.enums.OutboxStatus;
import travel_plan.feedback.repository.OutboxEventRepository;

class FeedbackOutboxPublisherTest {

    private final Instant now = Instant.parse("2026-01-10T12:00:00Z");
    private OutboxEventRepository outboxEventRepository;
    private KafkaTemplate<String, String> kafkaTemplate;
    private FeedbackOutboxPublisher publisher;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        outboxEventRepository = mock(OutboxEventRepository.class);
        kafkaTemplate = mock(KafkaTemplate.class);
        publisher = new FeedbackOutboxPublisher(
                outboxEventRepository,
                kafkaTemplate,
                Clock.fixed(now, ZoneOffset.UTC),
                "feedback-events",
                50,
                1000L,
                60L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void successfulPublishMarksEventPublished() {
        OutboxEvent event = pendingEvent();
        when(outboxEventRepository.findDueForUpdate(
                OutboxStatus.PENDING, now, PageRequest.of(0, 50)))
                .thenReturn(new PageImpl<>(List.of(event)));
        when(kafkaTemplate.send(
                eq("feedback-events"),
                eq(event.getAggregateId().toString()),
                eq(event.getPayload())))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        int published = publisher.publishPending();

        assertThat(published).isEqualTo(1);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(event.getPublishedAt()).isEqualTo(now);
        assertThat(event.getAttempts()).isZero();
        verify(kafkaTemplate).send(
                "feedback-events",
                event.getAggregateId().toString(),
                event.getPayload());
        verify(outboxEventRepository).save(event);
    }

    @Test
    @SuppressWarnings("unchecked")
    void failedPublishLeavesEventPendingWithBackoff() {
        OutboxEvent event = pendingEvent();
        when(outboxEventRepository.findDueForUpdate(
                OutboxStatus.PENDING, now, PageRequest.of(0, 50)))
                .thenReturn(new PageImpl<>(List.of(event)));
        when(kafkaTemplate.send(eq("feedback-events"), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        int published = publisher.publishPending();

        assertThat(published).isZero();
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.getAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).contains("broker down");
        assertThat(event.getNextAttemptAt()).isEqualTo(now.plusSeconds(1));
        assertThat(event.getPublishedAt()).isNull();
        verify(outboxEventRepository).save(event);
    }

    @Test
    @SuppressWarnings("unchecked")
    void noDueEventsDoesNotSendAnything() {
        when(outboxEventRepository.findDueForUpdate(
                OutboxStatus.PENDING, now, PageRequest.of(0, 50)))
                .thenReturn(new PageImpl<>(List.of()));

        assertThat(publisher.publishPending()).isZero();

        verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
        verify(outboxEventRepository, never()).save(any());
    }

    private static OutboxEvent pendingEvent() {
        return OutboxEvent.pending(
                UUID.randomUUID(),
                UUID.randomUUID(),
                OutboxEvent.EVENT_TYPE_FEEDBACK_CREATED,
                "{\"eventType\":\"FEEDBACK_CREATED\"}",
                Instant.parse("2026-01-10T11:59:00Z"));
    }
}
