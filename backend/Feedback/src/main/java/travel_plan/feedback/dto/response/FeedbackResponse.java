
package travel_plan.feedback.dto.response;

import java.time.Instant;
import java.util.UUID;

import travel_plan.feedback.model.Feedback;

public record FeedbackResponse(
        UUID id,
        UUID travelId,
        UUID subscriptionId,
        String travelerId,
        int rating,
        String comment,
        Instant createdAt,
        Instant updatedAt) {
    public static FeedbackResponse from(Feedback feedback) {
        return new FeedbackResponse(
                feedback.getId(),
                feedback.getTravelId(),
                feedback.getSubscriptionId(),
                feedback.getTravelerId(),
                feedback.getRating(),
                feedback.getComment(),
                feedback.getCreatedAt(),
                feedback.getUpdatedAt());
    }
}
