package travel_plan.feedback.client.dto;

import java.time.Instant;
import java.util.UUID;

public record SubscriptionSnapshot(
        UUID id,
        UUID travelId,
        String travelerId,
        String status,
        Instant confirmedAt
) {}