package travel_plan.travel.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import travel_plan.travel.model.Subscription;
import travel_plan.travel.model.enums.SubscriptionStatus;

public record TravelerParticipationResponse(
        UUID travelId, String travelTitle, LocalDate startDate, LocalDate endDate,
        SubscriptionStatus status, Instant subscribedAt) {

    public static TravelerParticipationResponse from(Subscription subscription) {
        return new TravelerParticipationResponse(
                subscription.getTravel().getId(), subscription.getTravel().getTitle(),
                subscription.getTravel().getStartDate(), subscription.getTravel().getEndDate(),
                subscription.getStatus(), subscription.getCreatedAt());
    }
}
