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

    @BeforeEach
    void setUp() {
        travelId = UUID.randomUUID();
        subscriptionId = UUID.randomUUID();
    }

    @Test
    void processesSubscriptionCreatedEvent() throws Exception {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID());
        payload.put("eventType", "SUBSCRIPTION_CREATED");
        payload.put("occurredAt", Instant.now().toString());
        payload.put("subscriptionId", subscriptionId);
        payload.put("travelId", travelId);
        payload.put("travelerId", "traveler-1");
        payload.put("status", "PENDING_PAYMENT");
        payload.put("amount", "100.00");
        payload.put("currency", "MAD");

        listener.onSubscriptionEvent(objectMapper.writeValueAsString(payload));

        verify(graphService).subscribeTraveler(eq("traveler-1"), eq(travelId), any());
        verify(graphService, never()).unsubscribeTraveler(any(), any());
    }

    @Test
    void processesSubscriptionConfirmedEvent() throws Exception {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID());
        payload.put("eventType", "SUBSCRIPTION_CONFIRMED");
        payload.put("occurredAt", Instant.now().toString());
        payload.put("subscriptionId", subscriptionId);
        payload.put("travelId", travelId);
        payload.put("travelerId", "traveler-1");

        listener.onSubscriptionEvent(objectMapper.writeValueAsString(payload));

        verify(graphService).subscribeTraveler(eq("traveler-1"), eq(travelId), any());
    }

    @Test
    void processesSubscriptionCancelledEvent() throws Exception {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID());
        payload.put("eventType", "SUBSCRIPTION_CANCELLED");
        payload.put("occurredAt", Instant.now().toString());
        payload.put("subscriptionId", subscriptionId);
        payload.put("travelId", travelId);
        payload.put("travelerId", "traveler-1");
        payload.put("paymentId", "payment-1");
        payload.put("refundNeeded", true);

        listener.onSubscriptionEvent(objectMapper.writeValueAsString(payload));

        verify(graphService).unsubscribeTraveler(eq("traveler-1"), eq(travelId));
    }

    @Test
    void rejectsEmptyPayload() {
        assertThatThrownBy(() -> listener.onSubscriptionEvent(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Empty");
    }

    @Test
    void rejectsMalformedPayload() {
        assertThatThrownBy(() -> listener.onSubscriptionEvent("not-json"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Malformed");
    }

    @Test
    void rejectsUnsupportedEventType() throws Exception {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventType", "UNKNOWN");
        payload.put("eventId", UUID.randomUUID());

        assertThatThrownBy(() -> listener.onSubscriptionEvent(objectMapper.writeValueAsString(payload)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported");
    }
}
