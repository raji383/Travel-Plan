package travel_plan.travel.dto.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SubscriptionCreatedEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        UUID subscriptionId,
        UUID travelId,
        String travelerId,
        String status,
        BigDecimal amount,
        String currency
) implements EventEnvelope {}
