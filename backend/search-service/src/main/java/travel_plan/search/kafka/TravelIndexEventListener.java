package travel_plan.search.kafka;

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

import travel_plan.search.document.TravelDocument;
import travel_plan.search.service.ElasticsearchService;

@Component
public class TravelIndexEventListener {

    private static final Logger log = LoggerFactory.getLogger(TravelIndexEventListener.class);

    private final ObjectMapper objectMapper;
    private final ElasticsearchService elasticsearchService;

    public TravelIndexEventListener(ObjectMapper objectMapper, ElasticsearchService elasticsearchService) {
        this.objectMapper = objectMapper;
        this.elasticsearchService = elasticsearchService;
    }

    @KafkaListener(topics = "${search.index-topic:travel-index-events}")
    public void onTravelIndexEvent(String payload) {
        if (payload == null || payload.isBlank()) {
            log.error("Empty search indexing event payload; routing to DLT");
            throw new IllegalArgumentException("Empty search indexing event payload");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(payload);
        } catch (JsonProcessingException exception) {
            log.error("Malformed search indexing event payload; routing to DLT. payload={}", payload, exception);
            throw new IllegalArgumentException("Malformed search indexing event payload", exception);
        }

        String eventType = root.path("eventType").asText("");
        UUID eventId = uuidOrNull(root.path("eventId"));
        UUID travelId = uuidOrNull(root.path("travelId"));
        if (eventId == null || eventType.isBlank() || instantOrNull(root.path("occurredAt")) == null) {
            log.error("Invalid search indexing event envelope (event {}, travel {}); routing to DLT",
                    eventId, travelId);
            throw new IllegalArgumentException("Invalid search indexing event envelope");
        }
        if (travelId == null) {
            throw new IllegalArgumentException("travelId is required");
        }

        try {
            switch (eventType) {
                case "TRAVEL_INDEX_UPSERTED" -> {
                    JsonNode documentNode = root.path("document");
                    if (documentNode.isMissingNode() || documentNode.isNull()) {
                        throw new IllegalArgumentException("document is required for TRAVEL_INDEX_UPSERTED");
                    }
                    TravelDocument document = objectMapper.treeToValue(documentNode, TravelDocument.class);
                    if (document.getId() == null) {
                        document.setId(travelId);
                    }
                    if (!travelId.equals(document.getId())) {
                        throw new IllegalArgumentException("Document id does not match travelId");
                    }
                    try {
                        elasticsearchService.index(document);
                    } catch (RuntimeException exception) {
                        log.error("Failed to index travel {} (event {}); retrying before DLT",
                                travelId, eventId, exception);
                        throw exception;
                    }
                    log.debug("Indexed travel {} from event {}", travelId, eventId);
                }
                case "TRAVEL_INDEX_DELETED" -> {
                    try {
                        elasticsearchService.delete(travelId);
                    } catch (RuntimeException exception) {
                        log.error("Failed to delete travel {} from index (event {}); retrying before DLT",
                                travelId, eventId, exception);
                        throw exception;
                    }
                    log.debug("Deleted travel {} from index from event {}", travelId, eventId);
                }
                default -> throw new IllegalArgumentException(
                        "Unsupported search indexing event type: " + eventType);
            }
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Invalid search indexing event document", exception);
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
                        .movePointRight(9).longValue();
                return Instant.ofEpochSecond(wholeSeconds, nanos);
            }
            return Instant.parse(node.asText());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
