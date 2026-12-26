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
                    Instant subscribedAt = instantOrNull(root.path("subscribedAt"));
                    travelGraphService.subscribeTraveler(travelerId, travelId, subscribedAt);
                    log.debug("Subscribed traveler {} to travel {} (event {})",
                            travelerId, travelId, eventId);
                }
                case "SUBSCRIPTION_CONFIRMED" -> {
                    Instant confirmedAt = instantOrNull(root.path("confirmedAt"));
                    travelGraphService.subscribeTraveler(travelerId, travelId, confirmedAt);
                    log.debug("Confirmed subscription for traveler {} to travel {} (event {})",
                            travelerId, travelId, eventId);
                }
                case "SUBSCRIPTION_CANCELLED" -> {
                    travelGraphService.unsubscribeTraveler(travelerId, travelId);
                    log.debug("Cancelled subscription for traveler {} to travel {} (event {})",
                            travelerId, travelId, eventId);
                }
                case "SUBSCRIPTION_EXPIRED" -> {
                    travelGraphService.unsubscribeTraveler(travelerId, travelId);
                    log.debug("Expired subscription for traveler {} to travel {} (event {})",
                            travelerId, travelId, eventId);
                }
                default -> {
                    log.error("Unsupported subscription event type '{}' (event {}, subscription {})",
                            eventType, eventId, subscriptionId);
                    throw new IllegalArgumentException("Unsupported subscription event type: " + eventType);
                }
            }
        } catch (IllegalArgumentException exception) {
            log.error("Invalid subscription event structure (event {}, subscription {}); routing to DLT",
                    eventId, subscriptionId, exception);
            throw exception;
        }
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
