package travel_plan.travel.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.enums.OutboxStatus;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Atomically claims due outbox rows for one aggregate head at a time.
     *
     * FOR UPDATE SKIP LOCKED lets multiple service instances publish disjoint
     * batches, while the NOT EXISTS predicate guarantees events for the same
     * aggregate are published in insertion order.
     */
    @Query(value = """
            SELECT e.*
            FROM travel_outbox_event e
            WHERE e.status = :status
              AND (e.next_attempt_at IS NULL OR e.next_attempt_at <= :now)
              AND NOT EXISTS (
                  SELECT 1
                  FROM travel_outbox_event earlier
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

    Optional<OutboxEvent> findByEventId(UUID eventId);
}
