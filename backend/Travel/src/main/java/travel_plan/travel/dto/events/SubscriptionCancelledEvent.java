package travel_plan.travel.dto.events;

import java.time.Instant;
import java.util.UUID;

public record SubscriptionCancelledEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        UUID subscriptionId,
        UUID travelId,
        String travelerId,
        String paymentId,
        boolean refundNeeded
) implements EventEnvelope {}
