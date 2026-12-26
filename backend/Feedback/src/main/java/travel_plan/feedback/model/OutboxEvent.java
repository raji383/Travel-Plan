package travel_plan.feedback.model;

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
import travel_plan.feedback.model.enums.OutboxStatus;

@Entity
@Table(
        name = "feedback_outbox_event",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_feedback_outbox_event_id",
                columnNames = "event_id"),
        indexes = @Index(
                name = "idx_feedback_outbox_status_created",
                columnList = "status, created_at"))
@Getter
@Setter
@NoArgsConstructor
public class OutboxEvent {

    public static final String AGGREGATE_TYPE_FEEDBACK = "FEEDBACK";
    public static final String EVENT_TYPE_FEEDBACK_CREATED = "FEEDBACK_CREATED";
    public static final String EVENT_TYPE_FEEDBACK_DELETED = "FEEDBACK_DELETED";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "aggregate_type", nullable = false)
    private String aggregateType = AGGREGATE_TYPE_FEEDBACK;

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
            UUID aggregateId,
            String eventType,
            String payload,
            Instant createdAt) {
        OutboxEvent event = new OutboxEvent();
        event.eventId = eventId;
        event.aggregateId = aggregateId;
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
        this.lastError = error;
        this.nextAttemptAt = nextAttemptAt;
    }
}
