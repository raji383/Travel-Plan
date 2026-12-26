package travel_plan.recommendation.dto.client;

import java.time.Instant;
import java.util.UUID;

public record FeedbackSnapshot(
        UUID id,
        UUID travelId,
        UUID subscriptionId,
        String travelerId,
        int rating,
        String comment,
        Instant createdAt,
        Instant updatedAt
) {}
