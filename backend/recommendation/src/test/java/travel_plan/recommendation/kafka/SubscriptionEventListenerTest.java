package travel_plan.recommendation.kafka;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import travel_plan.recommendation.service.TravelGraphService;

class SubscriptionEventListenerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final TravelGraphService graphService = mock(TravelGraphService.class);
    private final SubscriptionEventListener listener = new SubscriptionEventListener(objectMapper, graphService);

    private UUID travelId;
    private UUID subscriptionId;
    private Instant occurredAt;

    @BeforeEach
    void setUp() {
        travelId = UUID.randomUUID();
        subscriptionId = UUID.randomUUID();
        occurredAt = Instant.parse("2026-06-15T12:00:00Z");
    }

    @Test
    void processesSubscriptionCreatedEventUsingOccurredAt() throws Exception {
        UUID eventId = UUID.randomUUID();
        LinkedHashMap<String, Object> payload = basePayload(eventId, "SUBSCRIPTION_CREATED");
        payload.put("status", "PENDING_PAYMENT");
        payload.put("amount", "100.00");
        payload.put("currency", "MAD");

        listener.onSubscriptionEvent(objectMapper.writeValueAsString(payload));

        verify(graphService).handleSubscriptionCreated(
                eq(eventId), eq(subscriptionId), eq(travelId), eq("traveler-1"), eq(occurredAt));
        verify(graphService, never()).handleSubscriptionCancelled(any(), any(), any(), any(), any());
    }

    @Test
    void processesSubscriptionConfirmedEventUsingOccurredAt() throws Exception {
        UUID eventId = UUID.randomUUID();
        LinkedHashMap<String, Object> payload = basePayload(eventId, "SUBSCRIPTION_CONFIRMED");

        listener.onSubscriptionEvent(objectMapper.writeValueAsString(payload));

        verify(graphService).handleSubscriptionConfirmed(
                eq(eventId), eq(subscriptionId), eq(travelId), eq("traveler-1"), eq(occurredAt));
    }

    @Test
    void processesSubscriptionCancelledAndExpiredEvents() throws Exception {
        UUID cancelId = UUID.randomUUID();
        LinkedHashMap<String, Object> cancelled = basePayload(cancelId, "SUBSCRIPTION_CANCELLED");
        cancelled.put("paymentId", "payment-1");
        cancelled.put("refundNeeded", true);

        listener.onSubscriptionEvent(objectMapper.writeValueAsString(cancelled));

        verify(graphService).handleSubscriptionCancelled(
                eq(cancelId), eq(subscriptionId), eq(travelId), eq("traveler-1"), eq(occurredAt));

        UUID expiredId = UUID.randomUUID();
        LinkedHashMap<String, Object> expired = basePayload(expiredId, "SUBSCRIPTION_EXPIRED");
        listener.onSubscriptionEvent(objectMapper.writeValueAsString(expired));

        verify(graphService).handleSubscriptionExpired(
                eq(expiredId), eq(subscriptionId), eq(travelId), eq("traveler-1"), eq(occurredAt));
    }

    @Test
    void rejectsMissingOccurredAtEvenWhenLegacyTimestampFieldsExist() throws Exception {
        LinkedHashMap<String, Object> payload = basePayload(UUID.randomUUID(), "SUBSCRIPTION_CONFIRMED");
        payload.remove("occurredAt");
        payload.put("confirmedAt", occurredAt.toString());
        payload.put("subscribedAt", occurredAt.toString());

        assertThatThrownBy(() -> listener.onSubscriptionEvent(objectMapper.writeValueAsString(payload)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("occurredAt");
        verify(graphService, never()).handleSubscriptionConfirmed(any(), any(), any(), any(), any());
    }

    @Test
    void rejectsMissingIdentityFields() throws Exception {
        LinkedHashMap<String, Object> missingTravel = basePayload(UUID.randomUUID(), "SUBSCRIPTION_CREATED");
        missingTravel.remove("travelId");
        assertThatThrownBy(() -> listener.onSubscriptionEvent(objectMapper.writeValueAsString(missingTravel)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("travelId");

        LinkedHashMap<String, Object> missingTraveler = basePayload(UUID.randomUUID(), "SUBSCRIPTION_CREATED");
        missingTraveler.remove("travelerId");
        assertThatThrownBy(() -> listener.onSubscriptionEvent(objectMapper.writeValueAsString(missingTraveler)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("travelerId");
    }

    @Test
    void rejectsEmptyMalformedAndUnsupportedPayloads() throws Exception {
        assertThatThrownBy(() -> listener.onSubscriptionEvent(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Empty");
        assertThatThrownBy(() -> listener.onSubscriptionEvent("not-json"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Malformed");

        LinkedHashMap<String, Object> unsupported = basePayload(UUID.randomUUID(), "UNKNOWN");
        assertThatThrownBy(() -> listener.onSubscriptionEvent(objectMapper.writeValueAsString(unsupported)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported");
    }

    private LinkedHashMap<String, Object> basePayload(UUID eventId, String eventType) {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId);
        payload.put("eventType", eventType);
        payload.put("occurredAt", occurredAt.toString());
        payload.put("subscriptionId", subscriptionId);
        payload.put("travelId", travelId);
        payload.put("travelerId", "traveler-1");
        return payload;
    }
}
