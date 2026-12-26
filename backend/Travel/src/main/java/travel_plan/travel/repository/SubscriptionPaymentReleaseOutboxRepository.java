package travel_plan.travel.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import travel_plan.travel.model.SubscriptionPaymentReleaseOutboxEntry;

public interface SubscriptionPaymentReleaseOutboxRepository
        extends JpaRepository<SubscriptionPaymentReleaseOutboxEntry, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select entry from SubscriptionPaymentReleaseOutboxEntry entry "
            + "where entry.nextAttemptAt <= :now order by entry.createdAt")
    List<SubscriptionPaymentReleaseOutboxEntry> lockDue(@Param("now") Instant now);
}
