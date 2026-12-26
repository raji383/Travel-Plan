package travel_plan.feedback.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.model.enums.OutboxStatus;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Atomically claims due outbox rows using PostgreSQL FOR UPDATE SKIP LOCKED
     * so concurrent Feedback instances never publish the same row. Only the
     * oldest pending event of each aggregate is eligible, preserving per-feedback
     * ordering (created before deleted).
     */
    @Query(value = """
            SELECT e.*
            FROM feedback_outbox_event e
            WHERE e.status = :status
              AND (e.next_attempt_at IS NULL OR e.next_attempt_at <= :now)
              AND NOT EXISTS (
                  SELECT 1
                  FROM feedback_outbox_event earlier
                  WHERE earlier.aggregate_id = e.aggregate_id
                    AND earlier.status = :status
                    AND (earlier.created_at < e.created_at
                         OR (earlier.created_at = e.created_at AND earlier.id < e.id))
              )
            ORDER BY e.created_at ASC, e.id ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> findDueForUpdate(
            @Param("status") String status,
            @Param("now") Instant now,
            @Param("batchSize") int batchSize);

    boolean existsByAggregateIdAndEventType(UUID aggregateId, String eventType);
}
