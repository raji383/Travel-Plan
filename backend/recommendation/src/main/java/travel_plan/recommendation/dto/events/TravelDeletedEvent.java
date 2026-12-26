package travel_plan.recommendation.dto.events;

import java.time.Instant;
import java.util.UUID;

public record TravelDeletedEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        UUID travelId
) {}