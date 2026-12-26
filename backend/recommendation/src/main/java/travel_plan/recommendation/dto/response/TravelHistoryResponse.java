package travel_plan.recommendation.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TravelHistoryResponse(
        UUID travelId,
        UUID subscriptionId,
        String title,
        String subscriptionStatus,
        Instant confirmedAt,
        Instant cancelledAt,
        LocalDate startDate,
        LocalDate endDate,
        Integer rating,
        String comment
) {}
