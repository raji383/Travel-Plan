package travel_plan.recommendation.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;

import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.client.FeedbackSnapshot;
import travel_plan.recommendation.dto.client.SubscriptionSnapshot;
import travel_plan.recommendation.dto.response.RecommendationResponse;
import travel_plan.recommendation.dto.UserProfile;

/**
 * Pure scoring logic so recommendation behavior can be unit tested without
 * Neo4j, Kafka, or the other services.
 *
 * Signals used: destinations (cities/countries), activities, transport types,
 * price, duration, average rating, participation popularity, prior
 * participation, and feedback ratings.
 */
@Service
public class RecommendationScoringService {

    private static final double CITY_WEIGHT = 4.0;
    private static final double COUNTRY_WEIGHT = 2.0;
    private static final double ACTIVITY_WEIGHT = 2.5;
    private static final double TRANSPORT_WEIGHT = 1.0;
    private static final double PRICE_WEIGHT = 1.5;
    private static final double DURATION_WEIGHT = 1.0;
    private static final double QUALITY_WEIGHT = 0.4;
    private static final double POPULARITY_WEIGHT = 0.2;

    private final Clock clock;

    public RecommendationScoringService(Clock clock) {
        this.clock = clock;
    }

    public UserProfile buildProfile(
            List<SubscriptionSnapshot> subscriptions,
            List<FeedbackSnapshot> feedback,
            Map<UUID, TravelAttributes> catalog) {

        List<SubscriptionSnapshot> safeSubscriptions =
                subscriptions == null ? List.of() : subscriptions;
        List<FeedbackSnapshot> safeFeedback = feedback == null ? List.of() : feedback;
        Map<UUID, TravelAttributes> safeCatalog = catalog == null ? Map.of() : catalog;

        LocalDate today = LocalDate.now(clock);

        Map<UUID, FeedbackSnapshot> feedbackByTravel = new LinkedHashMap<>();
        for (FeedbackSnapshot entry : safeFeedback) {
            if (entry != null && entry.travelId() != null) {
                feedbackByTravel.putIfAbsent(entry.travelId(), entry);
            }
        }

        Map<String, Double> cityWeights = new LinkedHashMap<>();
        Map<String, Double> countryWeights = new LinkedHashMap<>();
        Map<String, Double> activityWeights = new LinkedHashMap<>();
        Map<String, Double> transportWeights = new LinkedHashMap<>();
        Set<UUID> participated = new HashSet<>();
        Set<UUID> excluded = new HashSet<>();
        Set<UUID> feedbackConsumed = new HashSet<>();

        PriceDurationAccumulator priceDuration = new PriceDurationAccumulator();

        for (SubscriptionSnapshot subscription : safeSubscriptions) {
            if (subscription == null || subscription.travelId() == null) {
                continue;
            }

            String status = subscription.status();
            if ("PENDING_PAYMENT".equals(status)) {
                excluded.add(subscription.travelId());
                continue;
            }

            TravelAttributes travel = safeCatalog.get(subscription.travelId());

            if ("CONFIRMED".equals(status)) {
                excluded.add(subscription.travelId());

                // Only completed travels (end date in the past) count as
                // prior participation. Future confirmed bookings are excluded
                // from recommendations but are not treated as completed trips.
                if (travel == null) {
                    continue;
                }
                if (travel.endDate() == null || !travel.endDate().isBefore(today)) {
                    continue;
                }

                participated.add(subscription.travelId());

                FeedbackSnapshot feedbackForTravel = feedbackByTravel.get(travel.travelId());
                int rating = feedbackForTravel == null ? 3 : feedbackForTravel.rating();
                if (feedbackForTravel != null) {
                    feedbackConsumed.add(travel.travelId());
                }
                double signal = ratingSignal(rating);

                applyTravelPreferences(
                        travel, signal, cityWeights, countryWeights,
                        activityWeights, transportWeights, priceDuration);
            } else if ("CANCELLED".equals(status) && travel != null) {
                // A cancelled trip is a weak negative signal for the same style.
                FeedbackSnapshot feedbackForTravel = feedbackByTravel.get(travel.travelId());
                double signal = feedbackForTravel == null
                        ? -0.25
                        : ratingSignal(feedbackForTravel.rating()) * 0.5;
                if (feedbackForTravel != null) {
                    feedbackConsumed.add(travel.travelId());
                }
                addWeights(cityWeights, travel.cities(), signal);
                addWeights(countryWeights, travel.countries(), signal);
                addWeights(activityWeights, travel.activities(), signal);
                addWeights(transportWeights, travel.transportTypes(), signal);
            } else if ("EXPIRED".equals(status)) {
                excluded.add(subscription.travelId());
            }
        }

        // Feedback not already used for a completed/cancelled subscription
        // still informs preferences exactly once (feedback-only history).
        for (FeedbackSnapshot entry : safeFeedback) {
            if (entry == null || entry.travelId() == null
                    || feedbackConsumed.contains(entry.travelId())) {
                continue;
            }
            TravelAttributes travel = safeCatalog.get(entry.travelId());
            if (travel == null) {
                continue;
            }
            double signal = ratingSignal(entry.rating());
            applyTravelPreferences(
                    travel, signal, cityWeights, countryWeights,
                    activityWeights, transportWeights, priceDuration);
        }

        return UserProfile.of(
                participated,
                excluded,
                cityWeights,
                countryWeights,
                activityWeights,
                transportWeights,
                priceDuration.averagePrice(),
                priceDuration.averageDuration()
        );
    }

    private static void applyTravelPreferences(
            TravelAttributes travel,
            double signal,
            Map<String, Double> cityWeights,
            Map<String, Double> countryWeights,
            Map<String, Double> activityWeights,
            Map<String, Double> transportWeights,
            PriceDurationAccumulator priceDuration) {
        addWeights(cityWeights, travel.cities(), signal);
        addWeights(countryWeights, travel.countries(), signal);
        addWeights(activityWeights, travel.activities(), signal);
        addWeights(transportWeights, travel.transportTypes(), signal);

        if (signal > 0) {
            priceDuration.add(travel, signal);
        }
    }

    private static final class PriceDurationAccumulator {
        private double priceSum;
        private double totalWeight;
        private long durationSum;
        private int durationCount;

        void add(TravelAttributes travel, double signal) {
            if (travel.finalPrice() != null) {
                priceSum += travel.finalPrice().doubleValue() * signal;
                totalWeight += signal;
            }
            if (travel.durationDays() > 0) {
                durationSum += travel.durationDays();
                durationCount++;
            }
        }

        BigDecimal averagePrice() {
            return totalWeight > 0
                    ? BigDecimal.valueOf(priceSum / totalWeight).setScale(2, RoundingMode.HALF_UP)
                    : null;
        }

        long averageDuration() {
            return durationCount == 0
                    ? 0
                    : Math.max(1, Math.round((double) durationSum / durationCount));
        }
    }

    public List<RecommendationResponse> recommend(
            UserProfile profile,
            List<TravelAttributes> candidates,
            int limit) {

        List<TravelAttributes> safeCandidates = candidates == null ? List.of() : candidates;
        int safeLimit = Math.max(1, Math.min(limit, 50));

        List<ScoredTravel> scored = new ArrayList<>();
        for (TravelAttributes candidate : safeCandidates) {
            if (candidate == null || candidate.travelId() == null) {
                continue;
            }
            if (profile != null && profile.excludedTravelIds().contains(candidate.travelId())) {
                continue;
            }
            scored.add(score(profile, candidate));
        }

        return scored.stream()
                .sorted(Comparator.comparingDouble(ScoredTravel::score).reversed()
                        .thenComparing(item -> item.travel().startDate(),
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(item -> item.travel().title(),
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(safeLimit)
                .map(ScoredTravel::toResponse)
                .toList();
    }

    private ScoredTravel score(UserProfile profile, TravelAttributes travel) {
        double score = 0.0;
        List<String> reasons = new ArrayList<>();

        boolean hasPreferences = profile != null &&
                (profile.cityWeights() != null && !profile.cityWeights().isEmpty()
                        || profile.countryWeights() != null && !profile.countryWeights().isEmpty()
                        || profile.activityWeights() != null && !profile.activityWeights().isEmpty()
                        || profile.transportWeights() != null && !profile.transportWeights().isEmpty());

        if (profile != null && hasPreferences) {
            double cityScore = matchScore(travel.cities(), profile.cityWeights()) * CITY_WEIGHT;
            double countryScore = matchScore(travel.countries(), profile.countryWeights())
                    * COUNTRY_WEIGHT;
            double activityScore = matchScore(travel.activities(), profile.activityWeights())
                    * ACTIVITY_WEIGHT;
            double transportScore = matchScore(travel.transportTypes(), profile.transportWeights())
                    * TRANSPORT_WEIGHT;

            score += cityScore + countryScore + activityScore + transportScore;

            List<String> positiveCities = matchedPositive(travel.cities(), profile.cityWeights());
            List<String> negativeCities = matchedNegative(travel.cities(), profile.cityWeights());
            if (!positiveCities.isEmpty()) {
                reasons.add("Matches your destination interest: " + String.join(", ", positiveCities));
            }
            if (!negativeCities.isEmpty()) {
                reasons.add("Similar destination to a poorly rated trip");
            }
            List<String> positiveActivities =
                    matchedPositive(travel.activities(), profile.activityWeights());
            List<String> negativeActivities =
                    matchedNegative(travel.activities(), profile.activityWeights());
            if (!positiveActivities.isEmpty()) {
                reasons.add("Includes activities you enjoyed: "
                        + String.join(", ", positiveActivities));
            }
            if (!negativeActivities.isEmpty()) {
                reasons.add("Includes activities you have rated poorly: "
                        + String.join(", ", negativeActivities));
            }
            List<String> positiveTransports =
                    matchedPositive(travel.transportTypes(), profile.transportWeights());
            List<String> negativeTransports =
                    matchedNegative(travel.transportTypes(), profile.transportWeights());
            if (!positiveTransports.isEmpty()) {
                reasons.add("Uses familiar transport types");
            }
            if (!negativeTransports.isEmpty()) {
                reasons.add("Uses transport types you have avoided");
            }

            double priceScore = similarity(
                    travel.finalPrice(),
                    profile.averagePrice(),
                    PRICE_WEIGHT);
            double durationScore = durationSimilarity(
                    travel.durationDays(),
                    profile.averageDurationDays());
            score += priceScore + durationScore;
            if (priceScore > PRICE_WEIGHT * 0.6) {
                reasons.add("Fits your usual price range");
            }
            if (durationScore > DURATION_WEIGHT * 0.6) {
                reasons.add("Similar trip duration to your past trips");
            }
        }

        double qualityScore = Math.max(0, Math.min(5, travel.averageRating())) * QUALITY_WEIGHT;
        double popularityScore = Math.log1p(Math.max(0, travel.participants())) * POPULARITY_WEIGHT;
        score += qualityScore + popularityScore;

        if (travel.averageRating() >= 4.0) {
            reasons.add("Highly rated by travelers");
        }
        if (travel.participants() > 0 && reasons.isEmpty()) {
            reasons.add("Popular with travelers");
        }
        if (reasons.isEmpty()) {
            reasons.add("Popular upcoming travel");
        }

        double rounded = BigDecimal.valueOf(score)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
        return new ScoredTravel(travel, rounded, reasons);
    }

    private static double ratingSignal(int rating) {
        return switch (rating) {
            case 5 -> 2.0;
            case 4 -> 1.5;
            case 3 -> 1.0;
            case 2 -> -0.5;
            default -> -1.0;
        };
    }

    private static void addWeights(
            Map<String, Double> target,
            List<String> values,
            double weight) {
        if (values == null) {
            return;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                target.merge(value, weight, Double::sum);
            }
        }
    }

    private static double matchScore(List<String> values, Map<String, Double> weights) {
        if (values == null || weights == null || weights.isEmpty()) {
            return 0.0;
        }
        double total = 0.0;
        Set<String> unique = new java.util.HashSet<>();
        for (String value : values) {
            if (value != null && unique.add(value)) {
                total += weights.getOrDefault(value, 0.0);
            }
        }
        return total;
    }

    private static List<String> matchedPositive(List<String> values, Map<String, Double> weights) {
        if (values == null || weights == null || weights.isEmpty()) {
            return List.of();
        }
        return values.stream()
                .filter(value -> value != null && weights.getOrDefault(value, 0.0) > 0)
                .distinct()
                .toList();
    }

    private static List<String> matchedNegative(List<String> values, Map<String, Double> weights) {
        if (values == null || weights == null || weights.isEmpty()) {
            return List.of();
        }
        return values.stream()
                .filter(value -> value != null && weights.getOrDefault(value, 0.0) < 0)
                .distinct()
                .toList();
    }

    private static double similarity(BigDecimal candidate, BigDecimal reference, double weight) {
        if (candidate == null || reference == null) {
            return 0.0;
        }
        double ref = Math.max(reference.doubleValue(), 1.0);
        double difference = Math.abs(candidate.doubleValue() - ref);
        return Math.max(0.0, 1.0 - difference / ref) * weight;
    }

    private static double durationSimilarity(long candidate, long reference) {
        if (candidate <= 0 || reference <= 0) {
            return 0.0;
        }
        double difference = Math.abs((double) candidate - reference);
        return Math.max(0.0, 1.0 - difference / Math.max(reference, 1.0)) * DURATION_WEIGHT;
    }

    private record ScoredTravel(
            TravelAttributes travel,
            double score,
            List<String> reasons
    ) {
        RecommendationResponse toResponse() {
            return new RecommendationResponse(
                    travel.travelId(),
                    travel.title(),
                    travel.startDate(),
                    travel.endDate(),
                    travel.durationDays(),
                    travel.finalPrice(),
                    travel.currency(),
                    travel.cities(),
                    travel.countries(),
                    travel.activities(),
                    travel.transportTypes(),
                    score,
                    reasons
            );
        }
    }
}
