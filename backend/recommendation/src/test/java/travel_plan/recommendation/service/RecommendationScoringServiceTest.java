package travel_plan.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.client.FeedbackSnapshot;
import travel_plan.recommendation.dto.client.SubscriptionSnapshot;
import travel_plan.recommendation.dto.response.RecommendationResponse;

class RecommendationScoringServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

    private final RecommendationScoringService service = new RecommendationScoringService(FIXED_CLOCK);

    private static final UUID PAST = UUID.randomUUID();
    private static final UUID SIMILAR = UUID.randomUUID();
    private static final UUID DIFFERENT = UUID.randomUUID();
    private static final UUID FUTURE = UUID.randomUUID();

    @Test
    void historyAndFeedbackChangeRecommendationOrder() {
        TravelAttributes past = travel(PAST, "Desert Trip",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride"), List.of("BUS"),
                "900.00", 5, 4.8, 10,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));

        TravelAttributes similar = travel(SIMILAR, "Atlas Escape",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride", "Hiking"), List.of("BUS"),
                "950.00", 5, 4.5, 4,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));

        TravelAttributes different = travel(DIFFERENT, "Nordic Cruise",
                List.of("Oslo"), List.of("Norway"),
                List.of("Museum"), List.of("PLANE"),
                "3000.00", 12, 5.0, 30,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 15));

        Map<UUID, TravelAttributes> catalog = Map.of(
                PAST, past,
                SIMILAR, similar,
                DIFFERENT, different);

        SubscriptionSnapshot subscription = confirmedSubscription(
                UUID.randomUUID(), PAST, "Desert Trip", "user-1",
                new BigDecimal("900.00"), "MAD", FIXED_NOW.minusSeconds(100000));
        FeedbackSnapshot feedback = new FeedbackSnapshot(
                UUID.randomUUID(), PAST, subscription.id(), "user-1",
                5, "Loved it", FIXED_NOW, null);

        var profile = service.buildProfile(List.of(subscription), List.of(feedback), catalog);
        List<RecommendationResponse> results =
                service.recommend(profile, List.of(different, similar), 10);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).travelId()).isEqualTo(SIMILAR);
        assertThat(results.get(0).reasons())
                .anyMatch(reason -> reason.contains("Marrakech"));
        assertThat(results.get(0).score()).isGreaterThan(results.get(1).score());
    }

    @Test
    void poorFeedbackPenalizesMatchingDestination() {
        TravelAttributes past = travel(PAST, "Bad Trip",
                List.of("Rome"), List.of("Italy"),
                List.of("Museum"), List.of("TRAIN"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        TravelAttributes rome = travel(SIMILAR, "Rome Again",
                List.of("Rome"), List.of("Italy"),
                List.of("Museum"), List.of("TRAIN"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
        TravelAttributes other = travel(DIFFERENT, "Lisbon",
                List.of("Lisbon"), List.of("Portugal"),
                List.of("Beach"), List.of("PLANE"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 15));

        Map<UUID, TravelAttributes> catalog = Map.of(
                PAST, past, SIMILAR, rome, DIFFERENT, other);

        SubscriptionSnapshot subscription = confirmedSubscription(
                UUID.randomUUID(), PAST, "Bad Trip", "user-1",
                new BigDecimal("1200.00"), "EUR", FIXED_NOW.minusSeconds(100000));
        FeedbackSnapshot feedback = new FeedbackSnapshot(
                UUID.randomUUID(), PAST, subscription.id(), "user-1",
                1, "Awful", FIXED_NOW, null);

        var profile = service.buildProfile(List.of(subscription), List.of(feedback), catalog);
        List<RecommendationResponse> results =
                service.recommend(profile, List.of(rome, other), 10);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).travelId()).isEqualTo(DIFFERENT);
        assertThat(results.get(0).score()).isGreaterThan(results.get(1).score());
        assertThat(results.get(1).travelId()).isEqualTo(SIMILAR);
    }

    @Test
    void excludesTravelsAlreadyBookedOrParticipatedIn() {
        TravelAttributes past = travel(PAST, "Desert Trip",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride"), List.of("BUS"),
                "900.00", 5, 4.8, 10,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, past);
        SubscriptionSnapshot subscription = confirmedSubscription(
                UUID.randomUUID(), PAST, "Desert Trip", "user-1",
                new BigDecimal("900.00"), "MAD", FIXED_NOW.minusSeconds(100000));

        var profile = service.buildProfile(List.of(subscription), List.of(), catalog);
        assertThat(service.recommend(profile, List.of(past), 10)).isEmpty();
    }

    @Test
    void excludesPendingPaymentTravelWithoutUsingItAsHistory() {
        TravelAttributes pending = travel(PAST, "Pending Trip",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride"), List.of("BUS"),
                "900.00", 5, 4.8, 10,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
        TravelAttributes other = travel(SIMILAR, "Other Trip",
                List.of("Rabat"), List.of("Morocco"),
                List.of("Museum"), List.of("BUS"),
                "900.00", 5, 4.8, 10,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 10));
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, pending, SIMILAR, other);
        SubscriptionSnapshot subscription = new SubscriptionSnapshot(
                UUID.randomUUID(), PAST, "Pending Trip", "user-1",
                "PENDING_PAYMENT", new BigDecimal("900.00"), "MAD",
                null, null, null, null);

        var profile = service.buildProfile(List.of(subscription), List.of(), catalog);

        assertThat(profile.hasHistory()).isFalse();
        assertThat(profile.excludedTravelIds()).contains(PAST);
        assertThat(service.recommend(profile, List.of(pending, other), 10))
                .extracting(RecommendationResponse::travelId)
                .containsExactly(SIMILAR);
    }

    @Test
    void cancelledTripActsAsWeakNegativeSignal() {
        TravelAttributes cancelled = travel(PAST, "Cancelled Trip",
                List.of("Rome"), List.of("Italy"),
                List.of("Museum"), List.of("TRAIN"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        TravelAttributes rome = travel(SIMILAR, "Rome Again",
                List.of("Rome"), List.of("Italy"),
                List.of("Museum"), List.of("TRAIN"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
        TravelAttributes other = travel(DIFFERENT, "Lisbon",
                List.of("Lisbon"), List.of("Portugal"),
                List.of("Beach"), List.of("PLANE"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 15));
        Map<UUID, TravelAttributes> catalog = Map.of(
                PAST, cancelled, SIMILAR, rome, DIFFERENT, other);
        SubscriptionSnapshot subscription = new SubscriptionSnapshot(
                UUID.randomUUID(), PAST, "Cancelled Trip", "user-1",
                "CANCELLED", new BigDecimal("1200.00"), "EUR",
                null, null, null, FIXED_NOW.minusSeconds(50000));

        var profile = service.buildProfile(List.of(subscription), List.of(), catalog);
        List<RecommendationResponse> results =
                service.recommend(profile, List.of(rome, other), 10);

        assertThat(results.get(0).travelId()).isEqualTo(DIFFERENT);
    }

    @Test
    void feedbackWithoutSubscriptionInformsProfile() {
        TravelAttributes rated = travel(PAST, "Loved",
                List.of("Rabat"), List.of("Morocco"),
                List.of("Museum"), List.of("BUS"),
                "500.00", 3, 4.0, 5,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        TravelAttributes matching = travel(SIMILAR, "Similar",
                List.of("Rabat"), List.of("Morocco"),
                List.of("Museum"), List.of("BUS"),
                "500.00", 3, 4.0, 5,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, rated, SIMILAR, matching);
        FeedbackSnapshot feedback = new FeedbackSnapshot(
                UUID.randomUUID(), PAST, UUID.randomUUID(), "user-1",
                5, "Great", FIXED_NOW, null);

        var profile = service.buildProfile(List.of(), List.of(feedback), catalog);
        List<RecommendationResponse> results =
                service.recommend(profile, List.of(matching), 10);

        assertThat(profile.hasHistory()).isTrue();
        assertThat(results).hasSize(1);
        assertThat(results.get(0).reasons())
                .anyMatch(r -> r.contains("Rabat") || r.contains("Morocco") || r.contains("Museum"));
    }

    @Test
    void handlesNullInputsAndLimitBounds() {
        var profile = service.buildProfile(null, null, null);
        assertThat(profile.hasHistory()).isFalse();
        assertThat(service.recommend(null, null, 10)).isEmpty();
        assertThat(service.recommend(profile, List.of(
                travel(SIMILAR, "A", List.of(), List.of(), List.of(), List.of(),
                        null, 0, 0, 0, null, null)), 0)).hasSize(1);
    }

    @Test
    void coldStartReturnsPopularUpcomingTravels() {
        TravelAttributes popular = travel(SIMILAR, "Popular",
                List.of("Paris"), List.of("France"),
                List.of("Museum"), List.of("TRAIN"),
                "800.00", 3, 4.5, 40,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
        TravelAttributes quiet = travel(DIFFERENT, "Quiet",
                List.of("Oslo"), List.of("Norway"),
                List.of("Hike"), List.of("BUS"),
                "800.00", 3, 4.0, 1,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 10));

        var profile = service.buildProfile(List.of(), List.of(), Map.of());
        List<RecommendationResponse> results =
                service.recommend(profile, List.of(quiet, popular), 10);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).travelId()).isEqualTo(SIMILAR);
        assertThat(results.get(0).reasons()).isNotEmpty();
    }

    @Test
    void weightedAveragePriceUsesSignalWeights() {
        TravelAttributes cheap = travel(PAST, "Cheap Trip",
                List.of("Rabat"), List.of("Morocco"),
                List.of("Museum"), List.of("BUS"),
                "500.00", 3, 5.0, 5,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        TravelAttributes expensive = travel(SIMILAR, "Expensive Trip",
                List.of("Fez"), List.of("Morocco"),
                List.of("Hike"), List.of("TRAIN"),
                "2000.00", 7, 3.0, 3,
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 10));
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, cheap, SIMILAR, expensive);

        SubscriptionSnapshot s1 = confirmedSubscription(
                UUID.randomUUID(), PAST, "Cheap Trip", "user-1",
                new BigDecimal("500.00"), "MAD", FIXED_NOW.minusSeconds(200000));
        SubscriptionSnapshot s2 = confirmedSubscription(
                UUID.randomUUID(), SIMILAR, "Expensive Trip", "user-1",
                new BigDecimal("2000.00"), "MAD", FIXED_NOW.minusSeconds(100000));

        FeedbackSnapshot f1 = new FeedbackSnapshot(UUID.randomUUID(), PAST, UUID.randomUUID(), "user-1",
                5, "Great", FIXED_NOW, null);
        FeedbackSnapshot f2 = new FeedbackSnapshot(UUID.randomUUID(), SIMILAR, UUID.randomUUID(), "user-1",
                3, "OK", FIXED_NOW, null);

        var profile = service.buildProfile(List.of(s1, s2), List.of(f1, f2), catalog);

        // Weighted average: (500*2.0 + 2000*1.0) / (2.0 + 1.0) = 3000/3 = 1000
        assertThat(profile.averagePrice()).isEqualByComparingTo("1000.00");
    }

    @Test
    void futureConfirmedBookingIsExcludedButNotParticipation() {
        TravelAttributes future = travel(FUTURE, "Future Trip",
                List.of("Paris"), List.of("France"),
                List.of("Museum"), List.of("TRAIN"),
                "1500.00", 5, 4.5, 20,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 15));
        TravelAttributes other = travel(SIMILAR, "Other Trip",
                List.of("Rabat"), List.of("Morocco"),
                List.of("Museum"), List.of("BUS"),
                "900.00", 4, 4.0, 5,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
        Map<UUID, TravelAttributes> catalog = Map.of(FUTURE, future, SIMILAR, other);

        SubscriptionSnapshot futureSub = confirmedSubscription(
                UUID.randomUUID(), FUTURE, "Future Trip", "user-1",
                new BigDecimal("1500.00"), "MAD", FIXED_NOW.minusSeconds(50000));

        var profile = service.buildProfile(List.of(futureSub), List.of(), catalog);

        // Future confirmed booking is excluded from recommendations
        assertThat(profile.excludedTravelIds()).contains(FUTURE);
        // But it is NOT counted as completed participation
        assertThat(profile.participatedTravelIds()).doesNotContain(FUTURE);
        assertThat(profile.hasHistory()).isFalse();

        // Only non-excluded travels are recommended
        List<RecommendationResponse> results =
                service.recommend(profile, List.of(future, other), 10);
        assertThat(results).extracting(RecommendationResponse::travelId)
                .containsExactly(SIMILAR);
    }

    @Test
    void completedConfirmedParticipationCountsAsHistory() {
        TravelAttributes past = travel(PAST, "Past Trip",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride"), List.of("BUS"),
                "900.00", 5, 4.8, 10,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, past);

        SubscriptionSnapshot pastSub = confirmedSubscription(
                UUID.randomUUID(), PAST, "Past Trip", "user-1",
                new BigDecimal("900.00"), "MAD", FIXED_NOW.minusSeconds(200000));

        var profile = service.buildProfile(List.of(pastSub), List.of(), catalog);

        assertThat(profile.participatedTravelIds()).contains(PAST);
        assertThat(profile.hasHistory()).isTrue();
    }

    @Test
    void negativePreferencesAreNotPresentedAsEnjoyed() {
        TravelAttributes past = travel(PAST, "Disliked Trip",
                List.of("Rome"), List.of("Italy"),
                List.of("Museum"), List.of("TRAIN"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        TravelAttributes rome = travel(SIMILAR, "Rome Again",
                List.of("Rome"), List.of("Italy"),
                List.of("Museum"), List.of("TRAIN"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
        TravelAttributes other = travel(DIFFERENT, "Lisbon",
                List.of("Lisbon"), List.of("Portugal"),
                List.of("Beach"), List.of("PLANE"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 15));
        Map<UUID, TravelAttributes> catalog = Map.of(
                PAST, past, SIMILAR, rome, DIFFERENT, other);

        SubscriptionSnapshot sub = confirmedSubscription(
                UUID.randomUUID(), PAST, "Disliked Trip", "user-1",
                new BigDecimal("1200.00"), "EUR", FIXED_NOW.minusSeconds(200000));
        FeedbackSnapshot feedback = new FeedbackSnapshot(UUID.randomUUID(), PAST, sub.id(), "user-1",
                1, "Awful", FIXED_NOW, null);

        var profile = service.buildProfile(List.of(sub), List.of(feedback), catalog);
        List<RecommendationResponse> results =
                service.recommend(profile, List.of(rome, other), 10);

        // Rome should be penalized, not presented as "enjoyed"
        assertThat(results.get(0).travelId()).isEqualTo(DIFFERENT);
        assertThat(results.get(1).reasons())
                .noneMatch(reason -> reason.contains("enjoyed"));
    }

    @Test
    void expiredSubscriptionIsExcluded() {
        TravelAttributes expired = travel(PAST, "Expired Trip",
                List.of("Rome"), List.of("Italy"),
                List.of("Museum"), List.of("TRAIN"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        TravelAttributes other = travel(SIMILAR, "Other Trip",
                List.of("Lisbon"), List.of("Portugal"),
                List.of("Beach"), List.of("PLANE"),
                "1200.00", 4, 2.0, 1,
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 15));
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, expired, SIMILAR, other);

        SubscriptionSnapshot expiredSub = new SubscriptionSnapshot(
                UUID.randomUUID(), PAST, "Expired Trip", "user-1",
                "EXPIRED", new BigDecimal("1200.00"), "EUR",
                null, null, null, null);

        var profile = service.buildProfile(List.of(expiredSub), List.of(), catalog);

        assertThat(profile.excludedTravelIds()).contains(PAST);
        assertThat(profile.participatedTravelIds()).doesNotContain(PAST);
        assertThat(profile.hasHistory()).isFalse();
    }

    @Test
    void completedConfirmedWithFeedbackCountsRatingOnce() {
        TravelAttributes past = travel(PAST, "Past Trip",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride"), List.of("BUS"),
                "900.00", 5, 4.8, 10,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, past);
        SubscriptionSnapshot subscription = confirmedSubscription(
                UUID.randomUUID(), PAST, "Past Trip", "user-1",
                new BigDecimal("900.00"), "MAD", FIXED_NOW.minusSeconds(200000));
        FeedbackSnapshot feedback = new FeedbackSnapshot(
                UUID.randomUUID(), PAST, subscription.id(), "user-1",
                5, "Loved it", FIXED_NOW, null);

        var profile = service.buildProfile(List.of(subscription), List.of(feedback), catalog);

        // ratingSignal(5) = 2.0, applied once (not again via the feedback-only loop).
        assertThat(profile.cityWeights()).containsEntry("Marrakech", 2.0);
        assertThat(profile.averagePrice()).isEqualByComparingTo("900.00");
        assertThat(profile.hasHistory()).isTrue();
    }

    @Test
    void completedConfirmedWithoutFeedbackUsesNeutralDefaultOnce() {
        TravelAttributes past = travel(PAST, "Past Trip",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride"), List.of("BUS"),
                "900.00", 5, 4.8, 10,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 10));
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, past);
        SubscriptionSnapshot subscription = confirmedSubscription(
                UUID.randomUUID(), PAST, "Past Trip", "user-1",
                new BigDecimal("900.00"), "MAD", FIXED_NOW.minusSeconds(200000));

        var profile = service.buildProfile(List.of(subscription), List.of(), catalog);

        // Neutral default rating 3 maps to signal 1.0, applied once.
        assertThat(profile.cityWeights()).containsEntry("Marrakech", 1.0);
        assertThat(profile.averagePrice()).isEqualByComparingTo("900.00");
        assertThat(profile.participatedTravelIds()).contains(PAST);
        assertThat(profile.hasHistory()).isTrue();
    }

    private static SubscriptionSnapshot confirmedSubscription(
            UUID id, UUID travelId, String title, String travelerId,
            BigDecimal amount, String currency, Instant confirmedAt) {
        return new SubscriptionSnapshot(id, travelId, title, travelerId,
                "CONFIRMED", amount, currency, null, null, confirmedAt, null);
    }

    private static TravelAttributes travel(
            UUID id,
            String title,
            List<String> cities,
            List<String> countries,
            List<String> activities,
            List<String> transports,
            String price,
            long duration,
            double rating,
            int participants,
            LocalDate startDate,
            LocalDate endDate) {
        return new TravelAttributes(
                id, title, "PUBLISHED",
                startDate, endDate,
                price == null ? null : new BigDecimal(price), "MAD", duration,
                cities, countries, activities, transports,
                rating, participants, participants);
    }
}
