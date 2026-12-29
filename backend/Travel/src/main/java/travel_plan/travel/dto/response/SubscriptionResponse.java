package travel_plan.travel.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import travel_plan.travel.model.Subscription;
import travel_plan.travel.model.enums.SubscriptionStatus;
import travel_plan.travel.model.enums.TravelStatus;

public record SubscriptionResponse(
        UUID id, UUID travelId, String travelTitle, String travelerId,
        SubscriptionStatus status, BigDecimal amount, String currency,
        Instant expiresAt, Instant createdAt, Instant confirmedAt, Instant cancelledAt,
        String travelerName, String travelerEmail,
        LocalDate travelStartDate, LocalDate travelEndDate, TravelStatus travelStatus) {

    public SubscriptionResponse(UUID id, UUID travelId, String travelTitle, String travelerId,
            SubscriptionStatus status, BigDecimal amount, String currency, Instant expiresAt,
            Instant createdAt, Instant confirmedAt, Instant cancelledAt) {
        this(id, travelId, travelTitle, travelerId, status, amount, currency, expiresAt,
                createdAt, confirmedAt, cancelledAt, null, null, null, null, null);
    }

    public SubscriptionResponse(UUID id, UUID travelId, String travelTitle, String travelerId,
            SubscriptionStatus status, BigDecimal amount, String currency, Instant expiresAt,
            Instant createdAt, Instant confirmedAt, Instant cancelledAt,
            String travelerName, String travelerEmail) {
        this(id, travelId, travelTitle, travelerId, status, amount, currency, expiresAt,
                createdAt, confirmedAt, cancelledAt, travelerName, travelerEmail, null, null, null);
    }

    public static SubscriptionResponse from(Subscription s) {
        return new SubscriptionResponse(
                s.getId(), s.getTravel().getId(), s.getTravel().getTitle(), s.getTravelerId(),
                s.getStatus(), s.getAmount(), s.getCurrency(),
                s.getExpiresAt(), s.getCreatedAt(), s.getConfirmedAt(), s.getCancelledAt(),
                null, null, s.getTravel().getStartDate(), s.getTravel().getEndDate(), s.getTravel().getStatus());
    }

    public SubscriptionResponse withTraveler(String name, String email) {
        return new SubscriptionResponse(id, travelId, travelTitle, travelerId, status, amount,
                currency, expiresAt, createdAt, confirmedAt, cancelledAt, name, email,
                travelStartDate, travelEndDate, travelStatus);
    }
}
