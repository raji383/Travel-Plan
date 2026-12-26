package travel_plan.travel.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.enums.OutboxStatus;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select e
            from OutboxEvent e
            where e.status = :status
              and (e.nextAttemptAt is null or e.nextAttemptAt <= :now)
            order by e.createdAt asc, e.id asc
            """)
    List<OutboxEvent> findDueForUpdate(
            @Param("status") OutboxStatus status,
            @Param("now") Instant now,
            Pageable pageable);

    boolean existsByAggregateIdAndEventType(UUID aggregateId, String eventType);

    Optional<OutboxEvent> findByEventId(UUID eventId);
}
