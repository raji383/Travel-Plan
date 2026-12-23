
package travel_plan.feedback.model;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "feedback",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_feedback_travel_traveler",
            columnNames = {"travel_id", "traveler_id"}
        ),
        @UniqueConstraint(
            name = "uk_feedback_subscription",
            columnNames = {"subscription_id"}
        )
    },
    indexes = {
        @Index(name = "idx_feedback_travel", columnList = "travel_id"),
        @Index(name = "idx_feedback_traveler", columnList = "traveler_id")
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "travel_id", nullable = false)
    private UUID travelId;

    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(name = "traveler_id", nullable = false)
    private String travelerId;

    @Min(1)
    @Max(5)
    @Column(nullable = false)
    private int rating;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
