package travel_plan.travel.search.model;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "travel_index_outbox", indexes = {
        @Index(name = "idx_travel_index_outbox_pending", columnList = "next_attempt_at, lease_until, created_at, id"),
        @Index(name = "idx_travel_index_outbox_travel_order", columnList = "travel_id, created_at, id")
})
@Getter
@NoArgsConstructor
public class TravelIndexOutboxEntry {

    public enum Operation {
        INDEX,
        DELETE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "travel_id", nullable = false)
    private UUID travelId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Operation operation;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", length = 2000)
    private String lastError;

    @Column(name = "claim_token")
    private UUID claimToken;

    @Column(name = "lease_until")
    private Instant leaseUntil;

    public static TravelIndexOutboxEntry index(UUID travelId) {
        return newEntry(travelId, Operation.INDEX);
    }

    public static TravelIndexOutboxEntry delete(UUID travelId) {
        return newEntry(travelId, Operation.DELETE);
    }

    private static TravelIndexOutboxEntry newEntry(UUID travelId, Operation operation) {
        TravelIndexOutboxEntry entry = new TravelIndexOutboxEntry();
        entry.travelId = travelId;
        entry.operation = operation;
        return entry;
    }

    @PrePersist
    void initializeTimestamps() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (nextAttemptAt == null) {
            nextAttemptAt = now;
        }
    }

    public void claim(UUID token, Instant expiresAt) {
        claimToken = token;
        leaseUntil = expiresAt;
    }
}
