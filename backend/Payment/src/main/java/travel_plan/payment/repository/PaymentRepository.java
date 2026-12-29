package travel_plan.payment.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import travel_plan.payment.model.Payment;
import travel_plan.payment.model.enums.PaymentStatus;
import travel_plan.payment.dto.response.PaymentMethodStat;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    List<Payment> findBySubscriptionIdAndStatusIn(UUID subscriptionId, Collection<PaymentStatus> statuses);

    List<Payment> findByTravelerIdOrderByCreatedAtDesc(String travelerId);

    @Query("""
        select new travel_plan.payment.dto.response.PaymentMethodStat(
            p.method, count(p), max(p.completedAt))
        from Payment p
        where p.travelerId = :travelerId and p.providerCaptureId is not null
        group by p.method
        """)
    List<PaymentMethodStat> findCapturedMethodStats(@Param("travelerId") String travelerId);

    @Query("""
        select p from Payment p
        where p.status = :status and p.travelNotifiedAt is null
          and p.updatedAt < :before and p.notifyAttempts < :maxAttempts
        """)
    List<Payment> findUnnotified(@Param("status") PaymentStatus status,
                                 @Param("before") Instant before,
                                 @Param("maxAttempts") int maxAttempts);

    List<Payment> findByStatusInAndUpdatedAtBefore(Collection<PaymentStatus> statuses, Instant before);
}
