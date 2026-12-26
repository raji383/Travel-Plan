package travel_plan.recommendation.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import travel_plan.recommendation.client.FeedbackServiceClient;
import travel_plan.recommendation.client.TravelServiceClient;
import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.UserProfile;
import travel_plan.recommendation.dto.client.FeedbackSnapshot;
import travel_plan.recommendation.dto.client.SubscriptionSnapshot;
import travel_plan.recommendation.dto.response.RecommendationResponse;
import travel_plan.recommendation.dto.response.TravelHistoryResponse;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final int CANDIDATE_POOL_SIZE = 200;

    private final TravelGraphService travelGraphService;
    private final RecommendationScoringService scoringService;
    private final TravelServiceClient travelServiceClient;
    private final FeedbackServiceClient feedbackServiceClient;
    private final Clock clock;

    public List<RecommendationResponse> getRecommendations(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        LocalDate today = LocalDate.now(clock);

        List<TravelAttributes> candidates =
                travelGraphService.findCandidates(today, CANDIDATE_POOL_SIZE);

        List<SubscriptionSnapshot> subscriptions = travelServiceClient.getMySubscriptions();
        List<FeedbackSnapshot> feedback = feedbackServiceClient.getMyFeedback();

        Map<UUID, TravelAttributes> catalog = new LinkedHashMap<>();
        for (TravelAttributes candidate : candidates) {
            if (candidate.travelId() != null) {
                catalog.put(candidate.travelId(), candidate);
            }
        }

        // History travels may no longer be in the upcoming candidate pool.
        List<UUID> missingHistoryIds = subscriptions.stream()
                .map(SubscriptionSnapshot::travelId)
                .filter(id -> id != null && !catalog.containsKey(id))
                .distinct()
                .toList();
        if (!missingHistoryIds.isEmpty()) {
            for (TravelAttributes historical : travelGraphService.findByIds(missingHistoryIds)) {
                if (historical.travelId() != null) {
                    catalog.put(historical.travelId(), historical);
                }
            }
        }

        UserProfile profile = scoringService.buildProfile(subscriptions, feedback, catalog);
        return scoringService.recommend(profile, candidates, safeLimit);
    }

    public List<TravelHistoryResponse> getHistory() {
        List<SubscriptionSnapshot> subscriptions = travelServiceClient.getMySubscriptions();
        if (subscriptions.isEmpty()) {
            return List.of();
        }

        List<FeedbackSnapshot> feedback = feedbackServiceClient.getMyFeedback();
        Map<UUID, FeedbackSnapshot> feedbackByTravel = feedback.stream()
                .filter(entry -> entry.travelId() != null)
                .collect(Collectors.toMap(
                        FeedbackSnapshot::travelId,
                        Function.identity(),
                        (first, ignored) -> first));

        List<UUID> travelIds = subscriptions.stream()
                .map(SubscriptionSnapshot::travelId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        Map<UUID, TravelAttributes> catalog = travelGraphService.findByIds(travelIds).stream()
                .collect(Collectors.toMap(
                        TravelAttributes::travelId,
                        Function.identity(),
                        (first, ignored) -> first));

        return subscriptions.stream()
                .map(subscription -> toHistory(
                        subscription,
                        catalog.get(subscription.travelId()),
                        feedbackByTravel.get(subscription.travelId())))
                .toList();
    }

    private static TravelHistoryResponse toHistory(
            SubscriptionSnapshot subscription,
            TravelAttributes travel,
            FeedbackSnapshot feedback) {
        String title = travel != null && travel.title() != null
                ? travel.title()
                : subscription.travelTitle();

        return new TravelHistoryResponse(
                subscription.travelId(),
                subscription.id(),
                title,
                subscription.status(),
                subscription.confirmedAt(),
                subscription.cancelledAt(),
                travel == null ? null : travel.startDate(),
                travel == null ? null : travel.endDate(),
                feedback == null ? null : feedback.rating(),
                feedback == null ? null : feedback.comment()
        );
    }
}
