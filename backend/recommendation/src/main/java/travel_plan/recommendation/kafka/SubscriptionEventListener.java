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
public class SubscriptionEventListener {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionEventListener.class);

    private final ObjectMapper objectMapper;
    private final TravelGraphService travelGraphService;

    @KafkaListener(topics = "${recommendation.subscription-topic:subscription-events}")
    public void onSubscriptionEvent(String payload) {
        if (payload == null || payload.isBlank()) {
            log.error("Empty subscription event payload; routing to DLT");
            throw new IllegalArgumentException("Empty subscription event payload");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(payload);
        } catch (JsonProcessingException exception) {
            log.error("Malformed subscription event payload; routing to DLT. payload={}", payload, exception);
            throw new IllegalArgumentException("Malformed subscription event payload", exception);
        }

        String eventType = root.path("eventType").asText("");
        UUID eventId = uuidOrNull(root.path("eventId"));
        UUID subscriptionId = uuidOrNull(root.path("subscriptionId"));
        UUID travelId = uuidOrNull(root.path("travelId"));
        String travelerId = root.path("travelerId").asText(null);

        try {
            switch (eventType) {
                case "SUBSCRIPTION_CREATED" -> {
                    Instant occurredAt = validate(root, "SUBSCRIPTION_CREATED",
                            eventId, subscriptionId, travelId, travelerId);
                    travelGraphService.handleSubscriptionCreated(
                            eventId, subscriptionId, travelId, travelerId, occurredAt);
                    log.debug("Recorded pending subscription {} for traveler {} to travel {} (event {})",
                            subscriptionId, travelerId, travelId, eventId);
                }
                case "SUBSCRIPTION_CONFIRMED" -> {
                    Instant occurredAt = validate(root, "SUBSCRIPTION_CONFIRMED",
                            eventId, subscriptionId, travelId, travelerId);
                    travelGraphService.handleSubscriptionConfirmed(
                            eventId, subscriptionId, travelId, travelerId, occurredAt);
                    log.debug("Confirmed subscription {} for traveler {} to travel {} (event {})",
                            subscriptionId, travelerId, travelId, eventId);
                }
                case "SUBSCRIPTION_CANCELLED" -> {
                    Instant occurredAt = validate(root, "SUBSCRIPTION_CANCELLED",
                            eventId, subscriptionId, travelId, travelerId);
                    travelGraphService.handleSubscriptionCancelled(
                            eventId, subscriptionId, travelId, travelerId, occurredAt);
                    log.debug("Cancelled subscription {} for traveler {} to travel {} (event {})",
                            subscriptionId, travelerId, travelId, eventId);
                }
                case "SUBSCRIPTION_EXPIRED" -> {
                    Instant occurredAt = validate(root, "SUBSCRIPTION_EXPIRED",
                            eventId, subscriptionId, travelId, travelerId);
                    travelGraphService.handleSubscriptionExpired(
                            eventId, subscriptionId, travelId, travelerId, occurredAt);
                    log.debug("Expired subscription {} for traveler {} to travel {} (event {})",
                            subscriptionId, travelerId, travelId, eventId);
                }
                default -> {
                    log.error("Unsupported subscription event type '{}' (event {}, subscription {})",
                            eventType, eventId, subscriptionId);
                    throw new IllegalArgumentException("Unsupported subscription event type: " + eventType);
                }
            }
        } catch (IllegalArgumentException exception) {
            log.error("Invalid subscription event (event {}, subscription {}, travel {}, type {}): {}; "
                            + "routing to DLT",
                    eventId, subscriptionId, travelId, eventType, exception.getMessage());
            throw exception;
        }
    }

    private static Instant validate(
            JsonNode root,
            String eventType,
            UUID eventId,
            UUID subscriptionId,
            UUID travelId,
            String travelerId) {
        if (eventId == null) {
            throw new IllegalArgumentException(
                    "Invalid subscription event structure: eventId is required and must be a UUID");
        }
        Instant occurredAt = instantOrNull(root.path("occurredAt"));
        if (occurredAt == null) {
            throw new IllegalArgumentException(
                    "Invalid subscription event structure: occurredAt is required and must be an ISO-8601 instant");
        }
        if (subscriptionId == null) {
            throw new IllegalArgumentException(
                    "Invalid subscription event structure: subscriptionId is required and must be a UUID");
        }
        if (travelId == null) {
            throw new IllegalArgumentException(
                    "Invalid subscription event structure: travelId is required and must be a UUID");
        }
        if (travelerId == null || travelerId.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid subscription event structure: travelerId is required");
        }
        return occurredAt;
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
