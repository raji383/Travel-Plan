package travel_plan.feedback.repository;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import travel_plan.feedback.model.OutboxEvent;
import travel_plan.feedback.model.enums.OutboxStatus;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    @Query(
            "SELECT e FROM OutboxEvent e WHERE e.status = :status AND (e.nextAttemptAt IS NULL OR e.nextAttemptAt <= :now)")
    Page<OutboxEvent> findDueForUpdate(
            @Param("status") OutboxStatus status,
            @Param("now") java.time.Instant now,
            Pageable pageable);

    boolean existsByAggregateIdAndEventType(UUID aggregateId, String eventType);
}
