package travel_plan.travel.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import travel_plan.travel.exceptions.ApiException;
import travel_plan.travel.model.enums.SubscriptionStatus;

@Entity
@Table(name = "subscription")
@Getter
@Setter
@NoArgsConstructor
public class Subscription {

    public static final int CUTOFF_DAYS = 3;
    public static final long PAYMENT_HOLD_MINUTES = 15;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "travel_id", nullable = false)
    private Travel travel;

    @Column(name = "traveler_id", nullable = false)
    private String travelerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SubscriptionStatus status = SubscriptionStatus.PENDING_PAYMENT;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "payment_id")
    private String paymentId;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancelled_by")
    private String cancelledBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    @Version
    private Long version;

    public static Subscription create(Travel travel, String travelerId, Instant now) {
        Subscription s = new Subscription();
        s.travel = travel;
        s.travelerId = travelerId;
        s.amount = travel.getFinalPrice();
        s.currency = travel.getCurrency();
        s.expiresAt = now.plusSeconds(PAYMENT_HOLD_MINUTES * 60);
        return s;
    }

    public void confirm(String paymentId, Instant now) {
        if (status != SubscriptionStatus.PENDING_PAYMENT) {
            throw ApiException.badRequest("Only a pending subscription can be confirmed");
        }
        this.status = SubscriptionStatus.CONFIRMED;
        this.paymentId = paymentId;
        this.confirmedAt = now;
        this.expiresAt = null;
    }

    public void cancel(String by, LocalDate today, Instant now, boolean enforceCutoff) {
        if (status != SubscriptionStatus.PENDING_PAYMENT && status != SubscriptionStatus.CONFIRMED) {
            throw ApiException.conflict("Subscription is already " + status);
        }
        if (today.isAfter(travel.getEndDate())) {
            throw ApiException.conflict("This travel has ended and can no longer be cancelled");
        }
        if (enforceCutoff && today.isAfter(travel.getStartDate().minusDays(CUTOFF_DAYS))) {
            throw ApiException.conflict("Cancellation is closed 3 days before departure");
        }
        this.status = SubscriptionStatus.CANCELLED;
        this.cancelledAt = now;
        this.cancelledBy = by;
        this.expiresAt = null;
    }

    public void expire() {
        if (status == SubscriptionStatus.PENDING_PAYMENT) {
            this.status = SubscriptionStatus.EXPIRED;
            this.expiresAt = null;
        }
    }

    public boolean isOwnedBy(String userId) {
        return travelerId.equals(userId);
    }
}