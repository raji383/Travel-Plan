package travel_plan.recommendation.kafka;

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
        JsonNode root;
        String eventType;
        try {
            root = objectMapper.readTree(payload);
            eventType = root.path("eventType").asText("");
        } catch (JsonProcessingException exception) {
            // A malformed event can never succeed on retry, so drop it.
            log.error("Ignoring malformed travel event: {}", payload, exception);
            return;
        }

        try {
            switch (eventType) {
                case "TRAVEL_UPSERTED" -> {
                    TravelUpsertedEvent event =
                            objectMapper.treeToValue(root, TravelUpsertedEvent.class);
                    travelGraphService.upsertTravel(event);
                    log.debug("Synchronized travel {} in recommendation graph", event.travelId());
                }
                case "TRAVEL_DELETED" -> {
                    TravelDeletedEvent event =
                            objectMapper.treeToValue(root, TravelDeletedEvent.class);
                    travelGraphService.deleteTravel(event);
                    log.debug("Deleted travel {} from recommendation graph", event.travelId());
                }
                default -> log.warn("Ignoring unsupported travel event type: {}", eventType);
            }
        } catch (JsonProcessingException exception) {
            log.error("Ignoring travel event with invalid structure: {}", payload, exception);
        } catch (RuntimeException exception) {
            // Graph downtime is transient: rethrow so Kafka retries/recovers the event.
            log.error("Failed to apply travel event {}; it will be retried", eventType, exception);
            throw exception;
        }
    }
}
