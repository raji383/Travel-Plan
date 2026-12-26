package travel_plan.recommendation.dto.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SubscriptionSnapshot(
        UUID id,
        UUID travelId,
        String travelTitle,
        String travelerId,
        String status,
        BigDecimal amount,
        String currency,
        Instant expiresAt,
        Instant createdAt,
        Instant confirmedAt,
        Instant cancelledAt
) {}
