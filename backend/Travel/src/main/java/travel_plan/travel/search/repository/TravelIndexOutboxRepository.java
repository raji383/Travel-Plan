package travel_plan.travel.search.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import travel_plan.travel.search.model.TravelIndexOutboxEntry;

public interface TravelIndexOutboxRepository extends JpaRepository<TravelIndexOutboxEntry, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select entry from TravelIndexOutboxEntry entry where entry.nextAttemptAt <= :now order by entry.createdAt")
    List<TravelIndexOutboxEntry> lockPending(@Param("now") Instant now, Pageable pageable);
}
