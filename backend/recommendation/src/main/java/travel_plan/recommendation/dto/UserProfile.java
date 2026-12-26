package travel_plan.recommendation.dto;

import java.math.BigDecimal;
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
        Set<UUID> participated =
                participatedTravelIds == null ? Set.of() : Set.copyOf(participatedTravelIds);
        Map<String, Double> cities = cityWeights == null ? Map.of() : Map.copyOf(cityWeights);
        Map<String, Double> countries =
                countryWeights == null ? Map.of() : Map.copyOf(countryWeights);
        Map<String, Double> activities =
                activityWeights == null ? Map.of() : Map.copyOf(activityWeights);
        Map<String, Double> transports =
                transportWeights == null ? Map.of() : Map.copyOf(transportWeights);
        boolean hasHistory = !participated.isEmpty()
                || !cities.isEmpty()
                || !countries.isEmpty()
                || !activities.isEmpty()
                || !transports.isEmpty();
        return new UserProfile(
                participated,
                excludedTravelIds == null ? Set.of() : Set.copyOf(excludedTravelIds),
                cities,
                countries,
                activities,
                transports,
                averagePrice,
                averageDurationDays,
                hasHistory
        );
    }
}
