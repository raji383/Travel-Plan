package travel_plan.recommendation.kafka;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
    private UUID feedbackId;
    private Instant occurredAt;

    @BeforeEach
    void setUp() {
        travelId = UUID.randomUUID();
        feedbackId = UUID.randomUUID();
        occurredAt = Instant.parse("2026-06-15T12:00:00Z");
    }

    @Test
    void processesFeedbackCreatedEventUsingOccurredAt() throws Exception {
        UUID eventId = UUID.randomUUID();
        LinkedHashMap<String, Object> payload = basePayload(eventId, "FEEDBACK_CREATED");
        payload.put("rating", 5);
        payload.put("comment", "Great trip");

        listener.onFeedbackEvent(objectMapper.writeValueAsString(payload));

        verify(graphService).rateTravel(
                eq(eventId), eq(feedbackId), eq(travelId), eq("traveler-1"), eq(5), eq(occurredAt));
        verify(graphService, never()).unrateTravel(any(), any(), any(), any(), any());
    }

    @Test
    void processesFeedbackDeletedEventUsingEnvelopeIdentifiers() throws Exception {
        UUID eventId = UUID.randomUUID();
        LinkedHashMap<String, Object> payload = basePayload(eventId, "FEEDBACK_DELETED");

        listener.onFeedbackEvent(objectMapper.writeValueAsString(payload));

        verify(graphService).unrateTravel(
                eq(eventId), eq(feedbackId), eq(travelId), eq("traveler-1"), eq(occurredAt));
    }

    @Test
    void rejectsMissingOccurredAtEvenWhenRatedAtIsPresent() throws Exception {
        LinkedHashMap<String, Object> payload = basePayload(UUID.randomUUID(), "FEEDBACK_CREATED");
        payload.remove("occurredAt");
        payload.put("ratedAt", occurredAt.toString());
        payload.put("rating", 4);

        assertThatThrownBy(() -> listener.onFeedbackEvent(objectMapper.writeValueAsString(payload)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("occurredAt");
        verify(graphService, never()).rateTravel(any(), any(), any(), any(), anyInt(), any());
    }

    @Test
    void rejectsInvalidRatingAndMissingDeleteIdentityFields() throws Exception {
        LinkedHashMap<String, Object> lowRating = basePayload(UUID.randomUUID(), "FEEDBACK_CREATED");
        lowRating.put("rating", 0);
        assertThatThrownBy(() -> listener.onFeedbackEvent(objectMapper.writeValueAsString(lowRating)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rating");

        LinkedHashMap<String, Object> highRating = basePayload(UUID.randomUUID(), "FEEDBACK_CREATED");
        highRating.put("rating", 6);
        assertThatThrownBy(() -> listener.onFeedbackEvent(objectMapper.writeValueAsString(highRating)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rating");

        LinkedHashMap<String, Object> missingTraveler = basePayload(UUID.randomUUID(), "FEEDBACK_DELETED");
        missingTraveler.remove("travelerId");
        assertThatThrownBy(() -> listener.onFeedbackEvent(objectMapper.writeValueAsString(missingTraveler)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("travelerId");

        LinkedHashMap<String, Object> missingTravel = basePayload(UUID.randomUUID(), "FEEDBACK_DELETED");
        missingTravel.remove("travelId");
        assertThatThrownBy(() -> listener.onFeedbackEvent(objectMapper.writeValueAsString(missingTravel)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("travelId");
    }

    @Test
    void rejectsEmptyMalformedAndUnsupportedPayloads() throws Exception {
        assertThatThrownBy(() -> listener.onFeedbackEvent(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Empty");
        assertThatThrownBy(() -> listener.onFeedbackEvent("not-json"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Malformed");

        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventType", "UNKNOWN");
        payload.put("eventId", UUID.randomUUID());
        assertThatThrownBy(() -> listener.onFeedbackEvent(objectMapper.writeValueAsString(payload)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported");
    }

    private LinkedHashMap<String, Object> basePayload(UUID eventId, String eventType) {
        LinkedHashMap<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId);
        payload.put("eventType", eventType);
        payload.put("occurredAt", occurredAt.toString());
        payload.put("feedbackId", feedbackId);
        payload.put("travelId", travelId);
        payload.put("travelerId", "traveler-1");
        return payload;
    }
}
