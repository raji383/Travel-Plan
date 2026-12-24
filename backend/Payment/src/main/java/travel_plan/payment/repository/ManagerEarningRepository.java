package travel_plan.payment.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import travel_plan.payment.model.ManagerEarning;

public interface ManagerEarningRepository extends JpaRepository<ManagerEarning, UUID> {
    Optional<ManagerEarning> findByPaymentId(UUID paymentId);
}