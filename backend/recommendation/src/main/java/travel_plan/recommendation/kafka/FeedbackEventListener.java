package travel_plan.recommendation.kafka;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import travel_plan.recommendation.service.TravelGraphService;

@Component
@RequiredArgsConstructor
public class FeedbackEventListener {

    private static final Logger log = LoggerFactory.getLogger(FeedbackEventListener.class);

    private final ObjectMapper objectMapper;
    private final TravelGraphService travelGraphService;

    @KafkaListener(topics = "${recommendation.feedback-topic:feedback-events}")
    public void onFeedbackEvent(String payload) {
        if (payload == null || payload.isBlank()) {
            log.error("Empty feedback event payload; routing to DLT");
            throw new IllegalArgumentException("Empty feedback event payload");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(payload);
        } catch (JsonProcessingException exception) {
            log.error("Malformed feedback event payload; routing to DLT. payload={}", payload, exception);
            throw new IllegalArgumentException("Malformed feedback event payload", exception);
        }

        String eventType = root.path("eventType").asText("");
        UUID eventId = uuidOrNull(root.path("eventId"));
        UUID feedbackId = uuidOrNull(root.path("feedbackId"));
        UUID travelId = uuidOrNull(root.path("travelId"));
        String travelerId = root.path("travelerId").asText(null);

        try {
            switch (eventType) {
                case "FEEDBACK_CREATED" -> {
                    Instant occurredAt = validate(root, eventId, feedbackId, travelId, travelerId);
                    int rating = readRating(root);
                    travelGraphService.rateTravel(
                            eventId, feedbackId, travelId, travelerId, rating, occurredAt);
                    log.debug("Rated travel {} by traveler {} with {} (event {})",
                            travelId, travelerId, rating, eventId);
                }
                case "FEEDBACK_DELETED" -> {
                    Instant occurredAt = validate(root, eventId, feedbackId, travelId, travelerId);
                    travelGraphService.unrateTravel(
                            eventId, feedbackId, travelId, travelerId, occurredAt);
                    log.debug("Removed rating for travel {} by traveler {} (event {})",
                            travelId, travelerId, eventId);
                }
                default -> {
                    log.error("Unsupported feedback event type '{}' (event {}, feedback {})",
                            eventType, eventId, feedbackId);
                    throw new IllegalArgumentException("Unsupported feedback event type: " + eventType);
                }
            }
        } catch (IllegalArgumentException exception) {
            log.error("Invalid feedback event (event {}, feedback {}, travel {}, type {}): {}; "
                            + "routing to DLT",
                    eventId, feedbackId, travelId, eventType, exception.getMessage());
            throw exception;
        }
    }

    private static Instant validate(
            JsonNode root,
            UUID eventId,
            UUID feedbackId,
            UUID travelId,
            String travelerId) {
        if (eventId == null) {
            throw new IllegalArgumentException(
                    "Invalid feedback event structure: eventId is required and must be a UUID");
        }
        Instant occurredAt = instantOrNull(root.path("occurredAt"));
        if (occurredAt == null) {
            throw new IllegalArgumentException(
                    "Invalid feedback event structure: occurredAt is required and must be an ISO-8601 instant");
        }
        if (feedbackId == null) {
            throw new IllegalArgumentException(
                    "Invalid feedback event structure: feedbackId is required and must be a UUID");
        }
        if (travelId == null) {
            throw new IllegalArgumentException(
                    "Invalid feedback event structure: travelId is required and must be a UUID");
        }
        if (travelerId == null || travelerId.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid feedback event structure: travelerId is required");
        }
        return occurredAt;
    }

    private static int readRating(JsonNode root) {
        JsonNode ratingNode = root.path("rating");
        if (ratingNode.isMissingNode() || ratingNode.isNull() || !ratingNode.isIntegralNumber()) {
            throw new IllegalArgumentException(
                    "Invalid feedback event structure: rating is required and must be an integer");
        }
        int rating = ratingNode.asInt();
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException(
                    "Invalid feedback event structure: rating must be between 1 and 5");
        }
        return rating;
    }

    private static UUID uuidOrNull(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        try {
            return UUID.fromString(node.asText());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static Instant instantOrNull(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        try {
            return Instant.parse(node.asText());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
