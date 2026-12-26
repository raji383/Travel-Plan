package travel_plan.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import travel_plan.recommendation.client.FeedbackServiceClient;
import travel_plan.recommendation.client.TravelServiceClient;
import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.client.FeedbackSnapshot;
import travel_plan.recommendation.dto.client.SubscriptionSnapshot;
import travel_plan.recommendation.dto.response.RecommendationResponse;
import travel_plan.recommendation.dto.response.TravelHistoryResponse;

class RecommendationServiceTest {

    private TravelGraphService graphService;
    private TravelServiceClient travelClient;
    private FeedbackServiceClient feedbackClient;
    private RecommendationService service;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-26T10:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        graphService = mock(TravelGraphService.class);
        travelClient = mock(TravelServiceClient.class);
        feedbackClient = mock(FeedbackServiceClient.class);
        service = new RecommendationService(
                graphService,
                new RecommendationScoringService(clock),
                travelClient,
                feedbackClient,
                clock);
    }

    @Test
    void returnsPersonalizedRecommendationsUsingHistoryAndFeedback() {
        UUID pastId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        TravelAttributes past = attributes(pastId, "Past", List.of("Rabat"), List.of("Museum"));
        TravelAttributes candidate = attributes(candidateId, "Next", List.of("Rabat"), List.of("Museum"));
        SubscriptionSnapshot subscription = new SubscriptionSnapshot(
                UUID.randomUUID(), pastId, "Past", "user",
                "CONFIRMED", BigDecimal.TEN, "MAD", null, null, Instant.now(), null);
        FeedbackSnapshot feedback = new FeedbackSnapshot(
                UUID.randomUUID(), pastId, subscription.id(), "user", 5, "Great", null, null);

        when(graphService.findCandidates(LocalDate.of(2026, 12, 26), 200))
                .thenReturn(List.of(candidate));
        when(travelClient.getMySubscriptions()).thenReturn(List.of(subscription));
        when(feedbackClient.getMyFeedback()).thenReturn(List.of(feedback));
        when(graphService.findByIds(List.of(pastId))).thenReturn(List.of(past));

        List<RecommendationResponse> recommendations = service.getRecommendations(5);

        assertThat(recommendations).hasSize(1);
        assertThat(recommendations.get(0).travelId()).isEqualTo(candidateId);
    }

    @Test
    void clampsInvalidLimitAndHandlesEmptyGraph() {
        when(graphService.findCandidates(LocalDate.of(2026, 12, 26), 200)).thenReturn(List.of());
        when(travelClient.getMySubscriptions()).thenReturn(List.of());
        when(feedbackClient.getMyFeedback()).thenReturn(List.of());

        assertThat(service.getRecommendations(0)).isEmpty();
        assertThat(service.getRecommendations(999)).isEmpty();
    }

    @Test
    void buildsHistoryWithTravelDatesAndFeedback() {
        UUID travelId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        SubscriptionSnapshot subscription = new SubscriptionSnapshot(
                subscriptionId, travelId, "Old Trip", "user",
                "CONFIRMED", BigDecimal.TEN, "MAD", null, null, Instant.parse("2026-01-01T00:00:00Z"), null);
        TravelAttributes travel = new TravelAttributes(
                travelId, "Old Trip", "ARCHIVED",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 5),
                BigDecimal.TEN, "MAD", 5,
                List.of("Rabat"), List.of("Morocco"), List.of(), List.of(),
                5.0, 1, 1);
        FeedbackSnapshot feedback = new FeedbackSnapshot(
                UUID.randomUUID(), travelId, subscriptionId, "user", 4, "Good", null, null);

        when(travelClient.getMySubscriptions()).thenReturn(List.of(subscription));
        when(feedbackClient.getMyFeedback()).thenReturn(List.of(feedback));
        when(graphService.findByIds(List.of(travelId))).thenReturn(List.of(travel));

        List<TravelHistoryResponse> history = service.getHistory();

        assertThat(history).hasSize(1);
        assertThat(history.get(0).title()).isEqualTo("Old Trip");
        assertThat(history.get(0).rating()).isEqualTo(4);
        assertThat(history.get(0).endDate()).isEqualTo(LocalDate.of(2026, 1, 5));
    }

    private static TravelAttributes attributes(
            UUID id, String title, List<String> cities, List<String> activities) {
        return new TravelAttributes(
                id, title, "PUBLISHED",
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 5),
                new BigDecimal("100.00"), "MAD", 5,
                cities, List.of("Morocco"), activities, List.of("BUS"),
                4.5, 2, 3);
    }
}
