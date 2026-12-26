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

class FeedbackEventListenerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final TravelGraphService graphService = mock(TravelGraphService.class);
    private final FeedbackEventListener listener = new FeedbackEventListener(objectMapper, graphService);

    private UUID travelId;

    @BeforeEach
    void setUp() {
        travelId = UUID.randomUUID();
    }

    @Test
    void processesFeedbackCreatedEvent() throws Exception {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID());
        payload.put("eventType", "FEEDBACK_CREATED");
        payload.put("occurredAt", Instant.now().toString());
        payload.put("feedbackId", UUID.randomUUID());
        payload.put("travelId", travelId);
        payload.put("travelerId", "traveler-1");
        payload.put("rating", 5);
        payload.put("comment", "Great trip");

        listener.onFeedbackEvent(objectMapper.writeValueAsString(payload));

        verify(graphService).rateTravel(eq("traveler-1"), eq(travelId), eq(5), any());
        verify(graphService, never()).unrateTravel(any(), any());
    }

    @Test
    void processesFeedbackDeletedEvent() throws Exception {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID());
        payload.put("eventType", "FEEDBACK_DELETED");
        payload.put("occurredAt", Instant.now().toString());
        payload.put("feedbackId", UUID.randomUUID());
        payload.put("travelId", travelId);
        payload.put("travelerId", "traveler-1");

        listener.onFeedbackEvent(objectMapper.writeValueAsString(payload));

        verify(graphService).unrateTravel(eq("traveler-1"), eq(travelId));
    }

    @Test
    void rejectsEmptyPayload() {
        assertThatThrownBy(() -> listener.onFeedbackEvent(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Empty");
    }

    @Test
    void rejectsMalformedPayload() {
        assertThatThrownBy(() -> listener.onFeedbackEvent("not-json"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Malformed");
    }

    @Test
    void rejectsUnsupportedEventType() throws Exception {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventType", "UNKNOWN");
        payload.put("eventId", UUID.randomUUID());

        assertThatThrownBy(() -> listener.onFeedbackEvent(objectMapper.writeValueAsString(payload)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported");
    }
}
