package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import travel_plan.travel.dto.events.SubscriptionCreatedEvent;
import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.enums.OutboxStatus;
import travel_plan.travel.repository.OutboxEventRepository;

class TravelSubscriptionOutboxServiceTest {

    private final Instant now = Instant.parse("2026-01-10T12:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private final OutboxEventRepository outboxEventRepository = mock(OutboxEventRepository.class);
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final TravelEventOutboxService service = new TravelEventOutboxService(
            outboxEventRepository,
            objectMapper,
            clock);

    @Test
    void enqueueSubscriptionCreatedStoresPendingEvent() {
        UUID subscriptionId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();

        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OutboxEvent outbox = service.enqueueSubscriptionEvent(
                subscriptionId,
                OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED,
                new SubscriptionCreatedEvent(
                        UUID.randomUUID(),
                        OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED,
                        now,
                        subscriptionId,
                        travelId,
                        "traveler-1",
                        "PENDING_PAYMENT",
                        new BigDecimal("100.00"),
                        "MAD"));

        assertThat(outbox.getEventType()).isEqualTo(OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED);
        assertThat(outbox.getAggregateId()).isEqualTo(subscriptionId);
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outbox.getCreatedAt()).isEqualTo(now);
    }


    @Test
    void reusesPayloadEventIdAsOutboxEventIdAndOccurredAt() throws Exception {
        UUID subscriptionId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        UUID travelId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-02-01T10:00:00Z");
        when(outboxEventRepository.save(any(OutboxEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        OutboxEvent outbox = service.enqueueSubscriptionEvent(
                subscriptionId,
                OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED,
                new SubscriptionCreatedEvent(
                        eventId,
                        OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED,
                        occurredAt,
                        subscriptionId,
                        travelId,
                        "traveler-1",
                        "PENDING_PAYMENT",
                        new BigDecimal("100.00"),
                        "MAD"));

        assertThat(outbox.getEventId()).isEqualTo(eventId);
        assertThat(outbox.getCreatedAt()).isEqualTo(occurredAt);
        SubscriptionCreatedEvent payload = objectMapper.readValue(
                outbox.getPayload(), SubscriptionCreatedEvent.class);
        assertThat(payload.eventId()).isEqualTo(outbox.getEventId());
        assertThat(payload.occurredAt()).isEqualTo(outbox.getCreatedAt());
    }

    @Test
    void rejectsEventWithMismatchedTypeOrMissingEnvelope() {
        UUID subscriptionId = UUID.randomUUID();
        SubscriptionCreatedEvent event = new SubscriptionCreatedEvent(
                UUID.randomUUID(), OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED, now,
                subscriptionId, UUID.randomUUID(), "traveler-1",
                "PENDING_PAYMENT", BigDecimal.TEN, "MAD");
        assertThatThrownBy(() -> service.enqueueSubscriptionEvent(
                subscriptionId, OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CONFIRMED, event))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not match");
        assertThatThrownBy(() -> service.enqueueSubscriptionEvent(
                subscriptionId, "OTHER", new Object()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNullSubscriptionId() {
        assertThatThrownBy(() -> service.enqueueSubscriptionEvent(
                null, OutboxEvent.EVENT_TYPE_SUBSCRIPTION_CREATED, new Object()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
