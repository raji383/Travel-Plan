package travel_plan.travel.dto.events;

import java.time.Instant;
import java.util.UUID;

public record SubscriptionConfirmedEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        UUID subscriptionId,
        UUID travelId,
        String travelerId
) implements EventEnvelope {}
