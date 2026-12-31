package travel_plan.travel.dto.events;

import java.time.Instant;
import java.util.UUID;

import travel_plan.travel.search.TravelIndexDocument;

/**
 * Asynchronous search indexing command persisted in the transactional outbox
 * and consumed by the search-service.
 */
public record TravelIndexEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        UUID travelId,
        TravelIndexDocument document
) implements EventEnvelope {
}
