
package travel_plan.feedback.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import travel_plan.feedback.client.TravelServiceClient;
import travel_plan.feedback.client.dto.SubscriptionSnapshot;
import travel_plan.feedback.client.dto.TravelSnapshot;
import travel_plan.feedback.dto.request.CreateFeedbackRequest;
import travel_plan.feedback.dto.response.FeedbackResponse;
import travel_plan.feedback.dto.response.ManagerRatingItem;
import travel_plan.feedback.dto.response.ManagerRatingsResponse;
import travel_plan.feedback.model.Feedback;
import travel_plan.feedback.repository.FeedbackRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FeedbackService {

        private final FeedbackRepository feedbackRepository;
        private final TravelServiceClient travelServiceClient;
        private final FeedbackPersistenceService feedbackPersistenceService;
        private final Clock clock;

        public FeedbackResponse create(
                        UUID requestedTravelId,
                        CreateFeedbackRequest request,
                        Authentication authentication) {
                String userId = authentication.getName();

                // 1. Verify subscription through Travel Service
                SubscriptionSnapshot subscription = travelServiceClient.getSubscription(
                                request.subscriptionId(),
                                userId,
                                extractRole(authentication));

                if (!"CONFIRMED".equals(subscription.status())) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "Only confirmed subscriptions can receive feedback");
                }

                if (!userId.equals(subscription.travelerId())) {
                        throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "You can only review your own subscription");
                }

                if (!requestedTravelId.equals(subscription.travelId())) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "Subscription does not belong to this travel");
                }

                // 2. Verify travel completion
                TravelSnapshot travel = travelServiceClient.getTravel(subscription.travelId(), userId, extractRole(authentication));

                if (travel.endDate() == null ||
                                !travel.endDate().isBefore(LocalDate.now(clock))) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "Feedback is allowed only after the travel end date");
                }

                if ("CANCELLED".equals(travel.status())) {
                        throw new ResponseStatusException(
                                        HttpStatus.BAD_REQUEST,
                                        "Cancelled travels cannot receive feedback");
                }

                // 3. Prevent duplicate feedback
                if (feedbackRepository.existsBySubscriptionId(subscription.id())) {
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Feedback already exists for this subscription");
                }

                // 4. Create feedback
                Feedback feedback = new Feedback();
                feedback.setTravelId(subscription.travelId());
                feedback.setSubscriptionId(subscription.id());
                feedback.setTravelerId(userId);
                feedback.setRating(request.rating());
                feedback.setComment(request.comment());

                try {
                        Feedback saved = feedbackPersistenceService.createWithEvent(feedback);
                        return FeedbackResponse.from(saved);
                } catch (DataIntegrityViolationException exception) {
                        // Handles concurrent duplicate submissions too
                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "Feedback already exists for this subscription");
                }
        }

        public List<FeedbackResponse> getMyFeedback(Authentication authentication) {
                String userId = authentication.getName();

                return feedbackRepository
                                .findAllByTravelerIdOrderByCreatedAtDesc(userId)
                                .stream()
                                .map(FeedbackResponse::from)
                                .toList();
        }

        public List<FeedbackResponse> getTravelFeedback(UUID travelId, Authentication authentication) {
                String userId = authentication.getName();
                String role = extractRole(authentication);

                // Verify the travel exists and check ownership for managers
                TravelSnapshot travel = travelServiceClient.getTravel(travelId, userId, role);

                return switch (role) {
                        case "TRAVELER" -> feedbackRepository
                                        .findAllByTravelIdAndTravelerId(travelId, userId)
                                        .stream()
                                        .map(FeedbackResponse::from)
                                        .toList();
                        case "TRAVEL_MANAGER" -> {
                                if (!userId.equals(travel.createdBy())) {
                                        throw new ResponseStatusException(
                                                        HttpStatus.FORBIDDEN,
                                                        "You can only view feedback for your own travels");
                                }
                                yield feedbackRepository
                                                .findAllByTravelIdOrderByCreatedAtDesc(travelId)
                                                .stream()
                                                .map(FeedbackResponse::from)
                                                .toList();
                        }
                        case "ADMIN" -> feedbackRepository
                                        .findAllByTravelIdOrderByCreatedAtDesc(travelId)
                                        .stream()
                                        .map(FeedbackResponse::from)
                                        .toList();
                        default -> throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "You are not allowed to view feedback");
                };
        }

        public List<FeedbackResponse> getManagerFeedback(Authentication authentication) {
                String userId = authentication.getName();
                requireRole(authentication, "TRAVEL_MANAGER");

                List<UUID> travelIds = travelServiceClient.getManagerTravelIds(userId);

                if (travelIds.isEmpty()) {
                        return List.of();
                }

                return feedbackRepository
                                .findAllByTravelIdInOrderByCreatedAtDesc(travelIds)
                                .stream()
                                .map(FeedbackResponse::from)
                                .toList();
        }

        public List<FeedbackResponse> getManagerTravelerFeedback(String travelerId, Authentication authentication) {
                requireRole(authentication, "TRAVEL_MANAGER");
                List<UUID> travelIds = travelServiceClient.getManagerTravelIds(authentication.getName());
                if (travelIds.isEmpty()) {
                        return List.of();
                }
                return feedbackRepository.findAllByTravelIdInAndTravelerIdOrderByCreatedAtDesc(travelIds, travelerId)
                                .stream().map(FeedbackResponse::from).toList();
        }

        public ManagerRatingsResponse getPublicManagerRatings(UUID managerId, int page, int size) {
                List<UUID> travelIds = travelServiceClient.getManagerTravelIds(managerId.toString());
                if (travelIds.isEmpty()) {
                        return new ManagerRatingsResponse(null, 0, List.of(), page, size, 0);
                }

                Object[] aggregate = feedbackRepository.getRatingAggregate(travelIds).get(0);
                Double average = aggregate[0] == null ? null : ((Number) aggregate[0]).doubleValue();
                long count = ((Number) aggregate[1]).longValue();
                var feedbackPage = feedbackRepository.findAllByTravelIdInOrderByCreatedAtDesc(
                        travelIds, PageRequest.of(page, size));
                var titles = travelServiceClient.getTravelSummaries(travelIds).stream()
                        .collect(java.util.stream.Collectors.toMap(
                                summary -> summary.id(), summary -> summary.title()));
                List<ManagerRatingItem> ratings = feedbackPage.getContent().stream()
                        .map(feedback -> new ManagerRatingItem(
                                feedback.getRating(), feedback.getComment(),
                                titles.getOrDefault(feedback.getTravelId(), "Travel"), feedback.getCreatedAt()))
                        .toList();
                return new ManagerRatingsResponse(average, count, ratings, page, size, feedbackPage.getTotalPages());
        }

        public List<FeedbackResponse> getAdminFeedback(Authentication authentication) {
                requireRole(authentication, "ADMIN");

                return feedbackRepository
                                .findAllByOrderByCreatedAtDesc()
                                .stream()
                                .map(FeedbackResponse::from)
                                .toList();
        }

        public void deleteFeedback(UUID feedbackId, Authentication authentication) {
                requireRole(authentication, "ADMIN");

                feedbackPersistenceService.deleteWithEvent(feedbackId);
        }

        private void requireRole(Authentication authentication, String expectedRole) {
                String role = extractRole(authentication);
                if (!expectedRole.equals(role)) {
                        throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "This action requires the " + expectedRole + " role");
                }
        }

        private String extractRole(Authentication authentication) {
                return authentication.getAuthorities().stream()
                                .map(authority -> authority.getAuthority())
                                .filter(authority -> authority.startsWith("ROLE_"))
                                .map(authority -> authority.substring(5))
                                .findFirst()
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.FORBIDDEN,
                                                "User role is missing"));
        }
}
