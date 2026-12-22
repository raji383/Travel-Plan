package travel_plan.travel.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import travel_plan.travel.model.Subscription;
import travel_plan.travel.model.enums.SubscriptionStatus;

public record SubscriptionResponse(
        UUID id, UUID travelId, String travelTitle, String travelerId,
        SubscriptionStatus status, BigDecimal amount, String currency,
        Instant expiresAt, Instant createdAt, Instant confirmedAt, Instant cancelledAt) {

    public static SubscriptionResponse from(Subscription s) {
        return new SubscriptionResponse(
                s.getId(), s.getTravel().getId(), s.getTravel().getTitle(), s.getTravelerId(),
                s.getStatus(), s.getAmount(), s.getCurrency(),
                s.getExpiresAt(), s.getCreatedAt(), s.getConfirmedAt(), s.getCancelledAt());
    }
}