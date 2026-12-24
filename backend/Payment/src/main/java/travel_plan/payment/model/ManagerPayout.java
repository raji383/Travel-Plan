package travel_plan.payment.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import travel_plan.payment.model.enums.PayoutStatus;

@Entity
@Table(name = "manager_payout", indexes = {
        @Index(name = "idx_payout_status_updated", columnList = "status, updated_at"),
        @Index(name = "idx_payout_manager", columnList = "manager_id")
})
@Getter
@NoArgsConstructor
public class ManagerPayout {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "sender_batch_id", nullable = false, unique = true, length = 64)
    private String senderBatchId;

    @Column(name = "paypal_batch_id", length = 64)
    private String paypalBatchId;

    @Column(name = "manager_id", nullable = false)
    private String managerId;

    @Column(name = "paypal_email", nullable = false, length = 127)
    private String paypalEmail;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PayoutStatus status = PayoutStatus.SENDING;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "paid_at")
    private Instant paidAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public static ManagerPayout create(String managerId, String paypalEmail,
                                       BigDecimal amount, String currency) {
        ManagerPayout p = new ManagerPayout();
        p.senderBatchId = "payout-" + UUID.randomUUID();
        p.managerId = managerId;
        p.paypalEmail = paypalEmail;
        p.amount = amount;
        p.currency = currency;
        return p;
    }

    public void markSubmitted(String batchId) {
        this.paypalBatchId = batchId;
        this.status = PayoutStatus.PROCESSING;
        this.failureReason = null;
    }

    public void recordAttemptFailure(String reason) {
        this.attempts++;
        this.failureReason = truncate(reason);
    }

    public void markPaid(Instant now) {
        this.status = PayoutStatus.PAID;
        this.paidAt = now;
        this.failureReason = null;
    }

    public void markFailed(String reason) {
        this.status = PayoutStatus.FAILED;
        this.failureReason = truncate(reason);
    }

    private static String truncate(String s) {
        return s == null ? null : s.substring(0, Math.min(s.length(), 255));
    }
}