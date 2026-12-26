package travel_plan.recommendation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Aggregated traveler preferences derived from prior participation and feedback.
 */
public record UserProfile(
        Set<UUID> participatedTravelIds,
        Set<UUID> excludedTravelIds,
        Map<String, Double> cityWeights,
        Map<String, Double> countryWeights,
        Map<String, Double> activityWeights,
        Map<String, Double> transportWeights,
        BigDecimal averagePrice,
        long averageDurationDays,
        boolean hasHistory
) {
    public static UserProfile empty(Set<UUID> excludedTravelIds) {
        return new UserProfile(
                Set.of(),
                excludedTravelIds == null ? Set.of() : excludedTravelIds,
                Map.of(),
                Map.of(),
                Map.of(),
                Map.of(),
                null,
                0,
                false
        );
    }

    public static UserProfile of(
            Set<UUID> participatedTravelIds,
            Set<UUID> excludedTravelIds,
            Map<String, Double> cityWeights,
            Map<String, Double> countryWeights,
            Map<String, Double> activityWeights,
            Map<String, Double> transportWeights,
            BigDecimal averagePrice,
            long averageDurationDays) {
        return new UserProfile(
                participatedTravelIds == null ? Set.of() : participatedTravelIds,
                excludedTravelIds == null ? Set.of() : excludedTravelIds,
                cityWeights == null ? Map.of() : Map.copyOf(cityWeights),
                countryWeights == null ? Map.of() : Map.copyOf(countryWeights),
                activityWeights == null ? Map.of() : Map.copyOf(activityWeights),
                transportWeights == null ? Map.of() : Map.copyOf(transportWeights),
                averagePrice,
                averageDurationDays,
                participatedTravelIds != null && !participatedTravelIds.isEmpty()
        );
    }
}
