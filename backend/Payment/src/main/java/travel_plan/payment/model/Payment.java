package travel_plan.payment.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import travel_plan.payment.exception.ApiException;
import travel_plan.payment.model.enums.PaymentMethod;
import travel_plan.payment.model.enums.PaymentProvider;
import travel_plan.payment.model.enums.PaymentStatus;

@Entity
@Table(name = "payments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_payment_idempotency_key", columnNames = "idempotency_key"),
        @UniqueConstraint(name = "uk_payment_provider_order", columnNames = { "provider", "provider_order_id" }),
        @UniqueConstraint(name = "uk_payment_provider_capture", columnNames = { "provider", "provider_capture_id" })
}, indexes = {
        @Index(name = "idx_payment_subscription", columnList = "subscription_id"),
        @Index(name = "idx_payment_traveler", columnList = "traveler_id"),
        @Index(name = "idx_payment_travel", columnList = "travel_id"),
        @Index(name = "idx_payment_status_updated", columnList = "status, updated_at")
})
@Getter
@Setter
@NoArgsConstructor
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // ids from the travel-service: no FK, different database
    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(name = "travel_id", nullable = false)
    private UUID travelId;

    @Column(name = "traveler_id", nullable = false)
    private String travelerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentProvider provider;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentStatus status = PaymentStatus.CREATED;

    // what the provider really charges
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    // what the subscription costs in the travel's currency (MAD), if converted
    @Column(name = "original_amount", precision = 12, scale = 2)
    private BigDecimal originalAmount;

    @Column(name = "original_currency", length = 3)
    private String originalCurrency;

    @Column(name = "exchange_rate", precision = 14, scale = 6)
    private BigDecimal exchangeRate;

    @Column(name = "provider_order_id")
    private String providerOrderId;

    @Column(name = "provider_capture_id")
    private String providerCaptureId;

    @Column(name = "provider_refund_id")
    private String providerRefundId;

    // sent to the provider as PayPal-Request-Id, so a retry never charges twice
    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    // last 4 digits and brand only (simulator); never the full card number
    @Column(name = "card_brand", length = 20)
    private String cardBrand;

    @Column(name = "card_last4", length = 4)
    private String cardLast4;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "refunded_at")
    private Instant refundedAt;

    // has the travel-service been told that this payment succeeded?
    @Column(name = "travel_notified_at")
    private Instant travelNotifiedAt;

    @Column(name = "notify_attempts", nullable = false)
    private int notifyAttempts = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    @Column(name = "manager_id")
    private String managerId;

    @Column(name = "travel_end_date")
    private LocalDate travelEndDate;

    public static Payment create(UUID subscriptionId, UUID travelId, String travelerId,
            PaymentProvider provider, PaymentMethod method,
            BigDecimal amount, String currency) {
        Payment p = new Payment();
        p.subscriptionId = subscriptionId;
        p.travelId = travelId;
        p.travelerId = travelerId;
        p.provider = provider;
        p.method = method;
        p.amount = amount;
        p.currency = currency;
        p.idempotencyKey = UUID.randomUUID().toString();
        return p;
    }

    public void markProcessing() {
        require(status == PaymentStatus.CREATED, "Only a created payment can start processing");
        status = PaymentStatus.PROCESSING;
    }

    public boolean markSucceeded(String captureId, Instant now) {
        if (status == PaymentStatus.SUCCEEDED && captureId.equals(providerCaptureId)) {
            return false;
        }
        require(status == PaymentStatus.CREATED || status == PaymentStatus.PROCESSING,
                "Cannot succeed a payment that is " + status);
        status = PaymentStatus.SUCCEEDED;
        providerCaptureId = captureId;
        completedAt = now;
        failureReason = null;
        return true;
    }

    public void markFailed(String reason) {
        require(status == PaymentStatus.CREATED || status == PaymentStatus.PROCESSING,
                "Cannot fail a payment that is " + status);
        status = PaymentStatus.FAILED;
        failureReason = reason == null ? null : reason.substring(0, Math.min(reason.length(), 255));
    }

    public void cancel() {
        require(status == PaymentStatus.CREATED || status == PaymentStatus.PROCESSING,
                "Cannot cancel a payment that is " + status);
        status = PaymentStatus.CANCELLED;
    }

    public void startRefund() {
        require(status == PaymentStatus.SUCCEEDED || status == PaymentStatus.REFUND_FAILED
                || status == PaymentStatus.REFUND_PENDING, "Cannot refund a payment that is " + status);
        status = PaymentStatus.REFUND_PENDING;
    }

    public void markRefunded(String refundId, Instant now) {
        require(status == PaymentStatus.REFUND_PENDING, "Refund was not started");
        status = PaymentStatus.REFUNDED;
        providerRefundId = refundId;
        refundedAt = now;
    }

    public void markRefundFailed(String reason) {
        require(status == PaymentStatus.REFUND_PENDING, "Refund was not started");
        status = PaymentStatus.REFUND_FAILED;
        failureReason = reason == null ? null : reason.substring(0, Math.min(reason.length(), 255));
    }

    public void markTravelNotified(Instant now) {

        travelNotifiedAt = now;
    }

    public void recordNotifyFailure() {
        notifyAttempts++;
    }

    public boolean isOwnedBy(String userId) {
        return travelerId.equals(userId);
    }

    private static void require(boolean ok, String message) {
        if (!ok)
            throw ApiException.conflict(message);
    }

    public void backToCreated() {
        require(status == PaymentStatus.PROCESSING, "Only a processing payment can go back to created");
        status = PaymentStatus.CREATED;
    }
}