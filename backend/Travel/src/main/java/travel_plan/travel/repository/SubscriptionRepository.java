package travel_plan.travel.repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

import travel_plan.travel.model.enums.SubscriptionStatus;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.model.Subscription;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

        interface ConfirmedSubscriberCount {
                UUID getTravelId();
                long getSubscriberCount();
        }

        @Query("select s.travel.id as travelId, count(s) as subscriberCount from Subscription s " +
                        "where s.status = :confirmed group by s.travel.id")
        List<ConfirmedSubscriberCount> countConfirmedSubscribersByTravel(
                        @Param("confirmed") SubscriptionStatus confirmed);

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

        long countByTravelerIdAndStatus(String travelerId, SubscriptionStatus status);

        @Query("select count(distinct s.travelerId) from Subscription s where s.travel.createdBy = :managerId and s.travel.status <> :draft and s.travel.status <> :cancelled and s.travel.endDate < :today and s.status = :confirmed")
        long countDistinctTravelersServed(@Param("managerId") String managerId,
                        @Param("draft") TravelStatus draft,
                        @Param("cancelled") TravelStatus cancelled,
                        @Param("today") LocalDate today,
                        @Param("confirmed") SubscriptionStatus confirmed);

        long countByTravelerIdAndStatusAndTravel_EndDateBeforeAndTravel_StatusNot(
                        String travelerId, SubscriptionStatus status, LocalDate endDate, TravelStatus excludedTravelStatus);

        long countByTravelerIdAndStatusAndCancelledBy(
                        String travelerId, SubscriptionStatus status, String cancelledBy);

        Optional<Subscription> findByTravel_IdAndTravelerIdAndStatus(
                        UUID travelId, String travelerId, SubscriptionStatus status);

        List<Subscription> findByTravel_IdOrderByCreatedAtDesc(UUID travelId);

        boolean existsByTravel_IdAndTravelerId(UUID travelId, String travelerId);

        List<Subscription> findByTravel_CreatedByAndTravelerIdOrderByCreatedAtDesc(String managerId, String travelerId);

        List<Subscription> findByTravel_IdAndStatusIn(UUID travelId, Collection<SubscriptionStatus> statuses);
}
