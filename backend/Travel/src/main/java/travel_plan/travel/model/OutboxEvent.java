package travel_plan.travel.model;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import travel_plan.travel.model.enums.OutboxStatus;

/**
 * Transactional outbox row. Business mutations and their outbox rows are
 * committed atomically; a separate publisher drains PENDING rows to Kafka.
 */
@Entity
@Table(
        name = "travel_outbox_event",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_travel_outbox_event_id",
                columnNames = "event_id"),
        indexes = @Index(
                name = "idx_travel_outbox_status_created",
                columnList = "status, created_at"))
@Getter
@Setter
@NoArgsConstructor
public class OutboxEvent {

    public static final String AGGREGATE_TYPE_TRAVEL = "TRAVEL";
    public static final String EVENT_TYPE_UPSERTED = "TRAVEL_UPSERTED";
    public static final String EVENT_TYPE_DELETED = "TRAVEL_DELETED";
    public static final String EVENT_TYPE_INDEX_UPSERTED = "TRAVEL_INDEX_UPSERTED";
    public static final String EVENT_TYPE_INDEX_DELETED = "TRAVEL_INDEX_DELETED";
    public static final String EVENT_TYPE_SUBSCRIPTION_CREATED = "SUBSCRIPTION_CREATED";
    public static final String EVENT_TYPE_SUBSCRIPTION_CONFIRMED = "SUBSCRIPTION_CONFIRMED";
    public static final String EVENT_TYPE_SUBSCRIPTION_CANCELLED = "SUBSCRIPTION_CANCELLED";
    public static final String EVENT_TYPE_SUBSCRIPTION_EXPIRED = "SUBSCRIPTION_EXPIRED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType = AGGREGATE_TYPE_TRAVEL;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OutboxStatus status = OutboxStatus.PENDING;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Version
    private Long version;

    public static OutboxEvent pending(
            UUID eventId,
            UUID travelId,
            String eventType,
            String payload,
            Instant createdAt) {
        OutboxEvent event = new OutboxEvent();
        event.eventId = eventId;
        event.aggregateId = travelId;
        event.eventType = eventType;
        event.payload = payload;
        event.createdAt = createdAt;
        event.status = OutboxStatus.PENDING;
        return event;
    }

    public void markPublished(Instant publishedAt) {
        this.status = OutboxStatus.PUBLISHED;
        this.publishedAt = publishedAt;
        this.lastError = null;
        this.nextAttemptAt = null;
    }

    public void recordFailure(String error, Instant nextAttemptAt) {
        this.attempts++;
        this.lastError = truncate(error);
        this.nextAttemptAt = nextAttemptAt;
    }

    private static String truncate(String error) {
        if (error == null) {
            return null;
        }
        return error.length() <= 4000 ? error : error.substring(0, 4000);
    }
}
