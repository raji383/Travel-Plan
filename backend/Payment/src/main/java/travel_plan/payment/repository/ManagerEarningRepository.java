package travel_plan.payment.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import travel_plan.payment.model.ManagerEarning;
import travel_plan.payment.model.enums.EarningStatus;

public interface ManagerEarningRepository extends JpaRepository<ManagerEarning, UUID> {
    Optional<ManagerEarning> findByPaymentId(UUID paymentId);

    List<ManagerEarning> findByStatusAndTravelEndDateBefore(EarningStatus status, LocalDate date);

    List<ManagerEarning> findByPayoutId(String payoutId);

    List<ManagerEarning> findByManagerIdOrderByCreatedAtDesc(String managerId);
}