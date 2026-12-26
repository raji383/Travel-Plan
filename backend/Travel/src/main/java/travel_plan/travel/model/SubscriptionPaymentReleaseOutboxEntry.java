package travel_plan.travel.model;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "subscription_payment_release_outbox", indexes = @Index(
        name = "idx_subscription_payment_release_outbox_due", columnList = "next_attempt_at, created_at"))
@Getter
@Setter
@NoArgsConstructor
public class SubscriptionPaymentReleaseOutboxEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(nullable = false, length = 64)
    private String reason;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(nullable = false)
    private int attempts;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static SubscriptionPaymentReleaseOutboxEntry create(UUID subscriptionId, String reason, Instant now) {
        var entry = new SubscriptionPaymentReleaseOutboxEntry();
        entry.subscriptionId = subscriptionId;
        entry.reason = reason;
        entry.nextAttemptAt = now;
        return entry;
    }
}
