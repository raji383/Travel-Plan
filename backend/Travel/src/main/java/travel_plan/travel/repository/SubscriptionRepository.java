package travel_plan.travel.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

import travel_plan.travel.model.enums.SubscriptionStatus;
import travel_plan.travel.model.Subscription;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

        @Query("""
                        select count(s) from Subscription s
                        where s.travel.id = :travelId
                          and (s.status = :confirmed
                               or (s.status = :pending and s.expiresAt > :now))
                        """)
        long countTakenSeats(@Param("travelId") UUID travelId,
                        @Param("confirmed") SubscriptionStatus confirmed,
                        @Param("pending") SubscriptionStatus pending,
                        @Param("now") Instant now);

        @Query("""
                        select count(s) > 0 from Subscription s
                        where s.travel.id = :travelId and s.travelerId = :travelerId
                          and s.status in (:statuses)
                        """)
        boolean existsActive(@Param("travelId") UUID travelId,
                        @Param("travelerId") String travelerId,
                        @Param("statuses") Collection<SubscriptionStatus> statuses);

        @Query("""
                        select count(s) from Subscription s
                        where s.travelerId = :travelerId
                          and s.status = :pending
                          and s.expiresAt > :now
                        """)
        long countActivePaymentHolds(@Param("travelerId") String travelerId,
                        @Param("pending") SubscriptionStatus pending,
                        @Param("now") Instant now);

        @Query("""
                        select count(s) > 0 from Subscription s
                        where s.travel.id = :travelId
                          and s.travelerId = :travelerId
                          and s.paymentId is null
                          and ((s.status = :expired and s.updatedAt >= :since)
                            or (s.status = :cancelled and s.cancelledAt >= :since))
                        """)
        boolean existsRecentUnpaidEnd(@Param("travelId") UUID travelId,
                        @Param("travelerId") String travelerId,
                        @Param("expired") SubscriptionStatus expired,
                        @Param("cancelled") SubscriptionStatus cancelled,
                        @Param("since") Instant since);

        List<Subscription> findByStatusAndExpiresAtBefore(SubscriptionStatus status, Instant now);

        List<Subscription> findByTravelerIdOrderByCreatedAtDesc(String travelerId);

        Optional<Subscription> findByTravel_IdAndTravelerIdAndStatus(
                        UUID travelId, String travelerId, SubscriptionStatus status);

        List<Subscription> findByTravel_IdOrderByCreatedAtDesc(UUID travelId);

        List<Subscription> findByTravel_IdAndStatusIn(UUID travelId, Collection<SubscriptionStatus> statuses);
}
