package travel_plan.recommendation.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record RecommendationResponse(
        UUID travelId,
        String title,
        LocalDate startDate,
        LocalDate endDate,
        long durationDays,
        BigDecimal finalPrice,
        String currency,
        List<String> cities,
        List<String> countries,
        List<String> activities,
        List<String> transportTypes,
        double score,
        List<String> reasons
) {}
