package travel_plan.payment.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import travel_plan.payment.model.ManagerPayout;
import travel_plan.payment.model.enums.PayoutStatus;

public interface ManagerPayoutRepository extends JpaRepository<ManagerPayout, UUID> {
    List<ManagerPayout> findByStatusAndUpdatedAtBefore(PayoutStatus status, Instant before);
    List<ManagerPayout> findByStatus(PayoutStatus status);
    List<ManagerPayout> findByManagerIdOrderByCreatedAtDesc(String managerId);
}