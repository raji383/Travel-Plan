package travel_plan.recommendation.kafka;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
import travel_plan.recommendation.dto.events.TravelDeletedEvent;
import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
import travel_plan.recommendation.service.TravelGraphService;

@Component
@RequiredArgsConstructor
public class TravelEventListener {

    private static final Logger log = LoggerFactory.getLogger(TravelEventListener.class);

    private final ObjectMapper objectMapper;
    private final TravelGraphService travelGraphService;

    @KafkaListener(topics = "${recommendation.travel-topic:travel-events}")
    public void onTravelEvent(String payload) {
        if (payload == null || payload.isBlank()) {
            log.error("Empty travel event payload; routing to DLT");
            throw new IllegalArgumentException("Empty travel event payload");
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(payload);
        } catch (JsonProcessingException exception) {
            log.error("Malformed travel event payload; routing to DLT. payload={}", payload, exception);
            throw new IllegalArgumentException("Malformed travel event payload", exception);
        }

        String eventType = root.path("eventType").asText("");
        UUID eventId = uuidOrNull(root.path("eventId"));
        UUID travelId = uuidOrNull(root.path("travelId"));

        try {
            switch (eventType) {
                case "TRAVEL_UPSERTED" -> {
                    validateEnvelope(root, "travel", eventId);
                    TravelUpsertedEvent event =
                            objectMapper.treeToValue(root, TravelUpsertedEvent.class);
                    if (event.travelId() == null) {
                        throw new IllegalArgumentException("travelId is required");
                    }
                    try {
                        travelGraphService.upsertTravel(event);
                        log.debug("Synchronized travel {} (event {}) in recommendation graph",
                                event.travelId(), event.eventId());
                    } catch (IllegalArgumentException exception) {
                        throw exception;
                    } catch (RuntimeException exception) {
                        log.error("Failed to apply TRAVEL_UPSERTED event {} for travel {}; "
                                        + "retrying before DLT",
                                event.eventId(), event.travelId(), exception);
                        throw exception;
                    }
                }
                case "TRAVEL_DELETED" -> {
                    validateEnvelope(root, "travel", eventId);
                    TravelDeletedEvent event =
                            objectMapper.treeToValue(root, TravelDeletedEvent.class);
                    if (event.travelId() == null) {
                        throw new IllegalArgumentException("travelId is required");
                    }
                    try {
                        travelGraphService.deleteTravel(event);
                        log.debug("Deleted travel {} (event {}) from recommendation graph",
                                event.travelId(), event.eventId());
                    } catch (IllegalArgumentException exception) {
                        throw exception;
                    } catch (RuntimeException exception) {
                        log.error("Failed to apply TRAVEL_DELETED event {} for travel {}; "
                                        + "retrying before DLT",
                                event.eventId(), event.travelId(), exception);
                        throw exception;
                    }
                }
                default -> {
                    log.error("Unsupported travel event type '{}' (event {}, travel {}); "
                                    + "routing to DLT",
                            eventType, eventId, travelId);
                    throw new IllegalArgumentException("Unsupported travel event type: " + eventType);
                }
            }
        } catch (JsonProcessingException exception) {
            log.error("Invalid travel event structure (event {}, travel {}); routing to DLT",
                    eventId, travelId, exception);
            throw new IllegalArgumentException("Invalid travel event structure", exception);
        } catch (IllegalArgumentException exception) {
            log.error("Invalid travel event (event {}, travel {}, type {}): {}; routing to DLT",
                    eventId, travelId, eventType, exception.getMessage());
            throw exception;
        }
    }

    private static void validateEnvelope(JsonNode root, String kind, UUID eventId) {
        if (eventId == null) {
            throw new IllegalArgumentException(
                    "Invalid " + kind + " event structure: eventId is required and must be a UUID");
        }
        String eventType = root.path("eventType").asText("");
        if (eventType.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid " + kind + " event structure: eventType is required");
        }
        Instant occurredAt = instantOrNull(root.path("occurredAt"));
        if (occurredAt == null) {
            throw new IllegalArgumentException(
                    "Invalid " + kind + " event structure: occurredAt is required and must be an ISO-8601 instant");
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
            if (node.isNumber()) {
                BigDecimal seconds = node.decimalValue();
                long wholeSeconds = seconds.setScale(0, RoundingMode.FLOOR).longValue();
                long nanos = seconds.subtract(BigDecimal.valueOf(wholeSeconds))
                        .movePointRight(9)
                        .longValue();
                return Instant.ofEpochSecond(wholeSeconds, nanos);
            }
            return Instant.parse(node.asText());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
