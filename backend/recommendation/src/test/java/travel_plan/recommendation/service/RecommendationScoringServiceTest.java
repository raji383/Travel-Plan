package travel_plan.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.client.FeedbackSnapshot;
import travel_plan.recommendation.dto.client.SubscriptionSnapshot;
import travel_plan.recommendation.dto.response.RecommendationResponse;

class RecommendationScoringServiceTest {

    private final RecommendationScoringService service = new RecommendationScoringService();

    private static final UUID PAST = UUID.randomUUID();
    private static final UUID SIMILAR = UUID.randomUUID();
    private static final UUID DIFFERENT = UUID.randomUUID();

    @Test
    void historyAndFeedbackChangeRecommendationOrder() {
        TravelAttributes past = travel(PAST, "Desert Trip",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride"), List.of("BUS"),
                "900.00", 5, 4.8, 10);

        TravelAttributes similar = travel(SIMILAR, "Atlas Escape",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride", "Hiking"), List.of("BUS"),
                "950.00", 5, 4.5, 4);

        TravelAttributes different = travel(DIFFERENT, "Nordic Cruise",
                List.of("Oslo"), List.of("Norway"),
                List.of("Museum"), List.of("PLANE"),
                "3000.00", 12, 5.0, 30);

        Map<UUID, TravelAttributes> catalog = Map.of(
                PAST, past,
                SIMILAR, similar,
                DIFFERENT, different);

        SubscriptionSnapshot subscription = new SubscriptionSnapshot(
                UUID.randomUUID(), PAST, "Desert Trip", "user-1",
                "CONFIRMED", new BigDecimal("900.00"), "MAD",
                null, null, null, null);
        FeedbackSnapshot feedback = new FeedbackSnapshot(
                UUID.randomUUID(), PAST, subscription.id(), "user-1",
                5, "Loved it", null, null);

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
                "1200.00", 4, 2.0, 1);
        TravelAttributes rome = travel(SIMILAR, "Rome Again",
                List.of("Rome"), List.of("Italy"),
                List.of("Museum"), List.of("TRAIN"),
                "1200.00", 4, 2.0, 1);
        TravelAttributes other = travel(DIFFERENT, "Lisbon",
                List.of("Lisbon"), List.of("Portugal"),
                List.of("Beach"), List.of("PLANE"),
                "1200.00", 4, 2.0, 1);

        Map<UUID, TravelAttributes> catalog = Map.of(
                PAST, past, SIMILAR, rome, DIFFERENT, other);

        SubscriptionSnapshot subscription = new SubscriptionSnapshot(
                UUID.randomUUID(), PAST, "Bad Trip", "user-1",
                "CONFIRMED", new BigDecimal("1200.00"), "EUR",
                null, null, null, null);
        FeedbackSnapshot feedback = new FeedbackSnapshot(
                UUID.randomUUID(), PAST, subscription.id(), "user-1",
                1, "Awful", null, null);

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
                "900.00", 5, 4.8, 10);
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, past);
        SubscriptionSnapshot subscription = new SubscriptionSnapshot(
                UUID.randomUUID(), PAST, "Desert Trip", "user-1",
                "CONFIRMED", new BigDecimal("900.00"), "MAD",
                null, null, null, null);

        var profile = service.buildProfile(List.of(subscription), List.of(), catalog);
        assertThat(service.recommend(profile, List.of(past), 10)).isEmpty();
    }

    @Test
    void excludesPendingPaymentTravelWithoutUsingItAsHistory() {
        TravelAttributes pending = travel(PAST, "Pending Trip",
                List.of("Marrakech"), List.of("Morocco"),
                List.of("Camel ride"), List.of("BUS"),
                "900.00", 5, 4.8, 10);
        TravelAttributes other = travel(SIMILAR, "Other Trip",
                List.of("Rabat"), List.of("Morocco"),
                List.of("Museum"), List.of("BUS"),
                "900.00", 5, 4.8, 10);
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
                "1200.00", 4, 2.0, 1);
        TravelAttributes rome = travel(SIMILAR, "Rome Again",
                List.of("Rome"), List.of("Italy"),
                List.of("Museum"), List.of("TRAIN"),
                "1200.00", 4, 2.0, 1);
        TravelAttributes other = travel(DIFFERENT, "Lisbon",
                List.of("Lisbon"), List.of("Portugal"),
                List.of("Beach"), List.of("PLANE"),
                "1200.00", 4, 2.0, 1);
        Map<UUID, TravelAttributes> catalog = Map.of(
                PAST, cancelled, SIMILAR, rome, DIFFERENT, other);
        SubscriptionSnapshot subscription = new SubscriptionSnapshot(
                UUID.randomUUID(), PAST, "Cancelled Trip", "user-1",
                "CANCELLED", new BigDecimal("1200.00"), "EUR",
                null, null, null, null);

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
                "500.00", 3, 4.0, 5);
        TravelAttributes matching = travel(SIMILAR, "Similar",
                List.of("Rabat"), List.of("Morocco"),
                List.of("Museum"), List.of("BUS"),
                "500.00", 3, 4.0, 5);
        Map<UUID, TravelAttributes> catalog = Map.of(PAST, rated, SIMILAR, matching);
        FeedbackSnapshot feedback = new FeedbackSnapshot(
                UUID.randomUUID(), PAST, UUID.randomUUID(), "user-1",
                5, "Great", null, null);

        var profile = service.buildProfile(List.of(), List.of(feedback), catalog);
        List<RecommendationResponse> results =
                service.recommend(profile, List.of(matching), 10);

        assertThat(profile.hasHistory()).isFalse();
        assertThat(results).hasSize(1);
    }

    @Test
    void handlesNullInputsAndLimitBounds() {
        var profile = service.buildProfile(null, null, null);
        assertThat(profile.hasHistory()).isFalse();
        assertThat(service.recommend(null, null, 10)).isEmpty();
        assertThat(service.recommend(profile, List.of(
                travel(SIMILAR, "A", List.of(), List.of(), List.of(), List.of(),
                        null, 0, 0, 0)), 0)).hasSize(1);
    }

    @Test
    void coldStartReturnsPopularUpcomingTravels() {
        TravelAttributes popular = travel(SIMILAR, "Popular",
                List.of("Paris"), List.of("France"),
                List.of("Museum"), List.of("TRAIN"),
                "800.00", 3, 4.5, 40);
        TravelAttributes quiet = travel(DIFFERENT, "Quiet",
                List.of("Oslo"), List.of("Norway"),
                List.of("Hike"), List.of("BUS"),
                "800.00", 3, 4.0, 1);

        var profile = service.buildProfile(List.of(), List.of(), Map.of());
        List<RecommendationResponse> results =
                service.recommend(profile, List.of(quiet, popular), 10);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).travelId()).isEqualTo(SIMILAR);
        assertThat(results.get(0).reasons()).isNotEmpty();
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
            int participants) {
        return new TravelAttributes(
                id, title, "PUBLISHED",
                LocalDate.now().plusDays(10),
                LocalDate.now().plusDays(10 + duration),
                price == null ? null : new BigDecimal(price), "MAD", duration,
                cities, countries, activities, transports,
                rating, participants, participants);
    }
}
