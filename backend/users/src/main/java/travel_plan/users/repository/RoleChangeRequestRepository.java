package travel_plan.users.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import travel_plan.users.model.RoleChangeRequest;

public interface RoleChangeRequestRepository extends JpaRepository<RoleChangeRequest, UUID> {
    Optional<RoleChangeRequest> findByTravelerId(UUID travelerId);
    List<RoleChangeRequest> findAllByOrderByCreatedAtDesc();
}
