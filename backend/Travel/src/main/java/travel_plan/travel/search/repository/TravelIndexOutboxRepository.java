package travel_plan.travel.search.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import travel_plan.travel.search.model.TravelIndexOutboxEntry;

public interface TravelIndexOutboxRepository extends JpaRepository<TravelIndexOutboxEntry, UUID> {

    @Query(value = """
            select candidate.*
            from travel_index_outbox candidate
            where candidate.next_attempt_at <= :now
              and (candidate.lease_until is null or candidate.lease_until <= :now)
              and not exists (
                  select 1
                  from travel_index_outbox earlier
                  where earlier.travel_id = candidate.travel_id
                    and (earlier.created_at, earlier.id) < (candidate.created_at, candidate.id)
              )
            order by candidate.created_at, candidate.id
            limit 20
            for update skip locked
            """, nativeQuery = true)
    List<TravelIndexOutboxEntry> lockClaimable(@Param("now") Instant now);

    @Modifying
    @Query(value = "delete from travel_index_outbox where id = :id and claim_token = :claimToken", nativeQuery = true)
    int deleteClaimed(@Param("id") UUID id, @Param("claimToken") UUID claimToken);

    @Modifying
    @Query(value = "update travel_index_outbox set lease_until = :leaseUntil where id = :id and claim_token = :claimToken", nativeQuery = true)
    int renewClaim(
            @Param("id") UUID id,
            @Param("claimToken") UUID claimToken,
            @Param("leaseUntil") Instant leaseUntil);

    @Modifying
    @Query(value = """
            update travel_index_outbox
            set attempts = attempts + 1,
                next_attempt_at = :nextAttemptAt,
                last_error = :lastError,
                claim_token = null,
                lease_until = null
            where id = :id and claim_token = :claimToken
            """, nativeQuery = true)
    int recordClaimFailure(
            @Param("id") UUID id,
            @Param("claimToken") UUID claimToken,
            @Param("nextAttemptAt") Instant nextAttemptAt,
            @Param("lastError") String lastError);
}
