package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import org.mockito.ArgumentMatchers;
import org.springframework.data.jpa.repository.Query;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.enums.OutboxStatus;
import travel_plan.travel.repository.OutboxEventRepository;

class TravelOutboxPublisherTest {

        private final Instant now = Instant.parse("2026-01-10T12:00:00Z");
        private OutboxEventRepository outboxEventRepository;
        private KafkaTemplate<String, String> kafkaTemplate;
        private TravelOutboxPublisher publisher;

        @BeforeEach
        @SuppressWarnings("unchecked")
        void setUp() {
                outboxEventRepository = mock(OutboxEventRepository.class);
                kafkaTemplate = mock(KafkaTemplate.class);
                publisher = new TravelOutboxPublisher(
                                outboxEventRepository,
                                kafkaTemplate,
                                Clock.fixed(now, ZoneOffset.UTC),
                                "travel-events",
                                50,
                                1000L,
                                60L);
        }

        @Test
        @SuppressWarnings("unchecked")
        void successfulPublishUsesTravelIdAsKeyAndMarksEventPublished() {
                OutboxEvent event = pendingEvent();
                when(outboxEventRepository.findDueForUpdate(
                                OutboxStatus.PENDING.name(), now, 50))
                                .thenReturn(List.of(event));
                when(kafkaTemplate.send("travel-events", event.getAggregateId().toString(), event.getPayload()))
                                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

                int published = publisher.publishPending();

                assertThat(published).isEqualTo(1);
                assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
                assertThat(event.getPublishedAt()).isEqualTo(now);
                assertThat(event.getAttempts()).isZero();
                assertThat(event.getLastError()).isNull();
                assertThat(event.getNextAttemptAt()).isNull();
                verify(kafkaTemplate).send(
                                "travel-events",
                                event.getAggregateId().toString(),
                                event.getPayload());
                verify(outboxEventRepository).save(event);
        }

        @Test
        @SuppressWarnings("unchecked")
        void failedPublishLeavesEventPendingWithBackoffForRetry() {
                OutboxEvent event = pendingEvent();
                when(outboxEventRepository.findDueForUpdate(
                                OutboxStatus.PENDING.name(), now, 50))
                                .thenReturn(List.of(event));
                when(kafkaTemplate.send(eq("travel-events"), anyString(), anyString()))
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
        void retryAfterBackoffMarksEventPublished() {
                OutboxEvent event = pendingEvent();
                when(outboxEventRepository.findDueForUpdate(
                                OutboxStatus.PENDING.name(), now, 50))
                                .thenReturn(List.of(event));
                when(kafkaTemplate.send(eq("travel-events"), anyString(), anyString()))
                                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

                publisher.publishPending();
                assertThat(event.getNextAttemptAt()).isEqualTo(now.plusSeconds(1));

                Instant later = now.plusSeconds(5);
                TravelOutboxPublisher laterPublisher = new TravelOutboxPublisher(
                                outboxEventRepository,
                                kafkaTemplate,
                                Clock.fixed(later, ZoneOffset.UTC),
                                "travel-events",
                                50,
                                1000L,
                                60L);
                when(outboxEventRepository.findDueForUpdate(
                                OutboxStatus.PENDING.name(), later, 50))
                                .thenReturn(List.of(event));
                when(kafkaTemplate.send(eq("travel-events"), anyString(), anyString()))
                                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

                int published = laterPublisher.publishPending();

                assertThat(published).isEqualTo(1);
                assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
                assertThat(event.getAttempts()).isEqualTo(1);
                assertThat(event.getPublishedAt()).isEqualTo(later);
                assertThat(event.getLastError()).isNull();
                assertThat(event.getNextAttemptAt()).isNull();
        }

        @Test
        @SuppressWarnings("unchecked")
        void oneFailureDoesNotBlockOtherDueEvents() {
                OutboxEvent failing = pendingEvent();
                OutboxEvent succeeding = pendingEvent();
                when(outboxEventRepository.findDueForUpdate(
                                OutboxStatus.PENDING.name(), now, 50))
                                .thenReturn(List.of(failing, succeeding));
                when(kafkaTemplate.send(
                                eq("travel-events"),
                                eq(failing.getAggregateId().toString()),
                                eq(failing.getPayload())))
                                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("first failed")));
                when(kafkaTemplate.send(
                                eq("travel-events"),
                                eq(succeeding.getAggregateId().toString()),
                                eq(succeeding.getPayload())))
                                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

                int published = publisher.publishPending();

                assertThat(published).isEqualTo(1);
                assertThat(failing.getStatus()).isEqualTo(OutboxStatus.PENDING);
                assertThat(failing.getAttempts()).isEqualTo(1);
                assertThat(succeeding.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
                verify(outboxEventRepository).save(failing);
                verify(outboxEventRepository).save(succeeding);
        }

        @Test
        @SuppressWarnings("unchecked")
        void noDueEventsDoesNotSendAnything() {
                when(outboxEventRepository.findDueForUpdate(
                                OutboxStatus.PENDING.name(), now, 50))
                                .thenReturn(List.of());

                assertThat(publisher.publishPending()).isZero();

                verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
                verify(outboxEventRepository, never()).save(ArgumentMatchers.any());
        }

        @Test
        @SuppressWarnings("unchecked")
        void routesTravelAndSubscriptionEventsToConfiguredTopics() {
                TravelOutboxPublisher routingPublisher = new TravelOutboxPublisher(
                                outboxEventRepository,
                                kafkaTemplate,
                                Clock.fixed(now, ZoneOffset.UTC),
                                "custom-travel-events",
                                "custom-subscription-events",
                                50,
                                1000L,
                                60L);
                OutboxEvent travel = OutboxEvent.pending(
                                UUID.randomUUID(), UUID.randomUUID(),
                                OutboxEvent.EVENT_TYPE_UPSERTED, "{}", now.minusSeconds(2));
                OutboxEvent subscription = OutboxEvent.pending(
                                UUID.randomUUID(), UUID.randomUUID(),
                                OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED, "{}", now.minusSeconds(1));
                when(outboxEventRepository.findDueForUpdate(OutboxStatus.PENDING.name(), now, 50))
                                .thenReturn(List.of(travel, subscription));
                when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

                int published = routingPublisher.publishPending();

                assertThat(published).isEqualTo(2);
                verify(kafkaTemplate).send(
                                "custom-travel-events", travel.getAggregateId().toString(), travel.getPayload());
                verify(kafkaTemplate).send(
                                "custom-subscription-events",
                                subscription.getAggregateId().toString(),
                                subscription.getPayload());
        }

        @Test
        @SuppressWarnings("unchecked")
        void failsClearlyOnUnsupportedEventTypeBeforeSending() {
                OutboxEvent travel = pendingEvent();
                OutboxEvent unknown = OutboxEvent.pending(
                                UUID.randomUUID(), UUID.randomUUID(), "UNKNOWN_EVENT", "{}", now.minusSeconds(1));
                when(outboxEventRepository.findDueForUpdate(OutboxStatus.PENDING.name(), now, 50))
                                .thenReturn(List.of(travel, unknown));

                assertThatThrownBy(() -> publisher.publishPending())
                                .isInstanceOf(IllegalStateException.class)
                                .hasMessageContaining("Unsupported travel outbox event type");

                verify(kafkaTemplate, never()).send(anyString(), anyString(), anyString());
                verify(outboxEventRepository, never()).save(ArgumentMatchers.any());
        }

        @Test
        void claimingQueryLocksSkippedRowsAndPreservesPerAggregateOrder() throws Exception {
                Query query = OutboxEventRepository.class
                                .getMethod("findDueForUpdate", String.class, Instant.class, int.class)
                                .getAnnotation(Query.class);

                assertThat(query).isNotNull();
                assertThat(query.nativeQuery()).isTrue();
                assertThat(query.value())
                                .contains("FOR UPDATE SKIP LOCKED")
                                .contains("NOT EXISTS")
                                .contains("earlier.aggregate_id = e.aggregate_id")
                                .contains("earlier.status = :status")
                                .contains("LIMIT :batchSize")
                                .contains("next_attempt_at <= :now");
        }

        private static OutboxEvent pendingEvent() {
                return OutboxEvent.pending(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                OutboxEvent.EVENT_TYPE_UPSERTED,
                                "{\"eventType\":\"TRAVEL_UPSERTED\"}",
                                Instant.parse("2026-01-10T11:59:00Z"));
        }
}
