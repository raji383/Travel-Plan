package travel_plan.recommendation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Travel graph data used by the recommendation scorer.
 */
public record TravelAttributes(
        UUID travelId,
        String title,
        String status,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal finalPrice,
        String currency,
        long durationDays,
        List<String> cities,
        List<String> countries,
        List<String> activities,
        List<String> transportTypes,
        double averageRating,
        int ratingCount,
        int participants
) {}
