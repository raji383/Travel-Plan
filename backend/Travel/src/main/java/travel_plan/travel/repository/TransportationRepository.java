package travel_plan.travel.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import travel_plan.travel.model.Transportation;

public interface TransportationRepository extends JpaRepository<Transportation, UUID> {
    @Query("select t.travel.id from Transportation t where t.id = :id")
    Optional<UUID> findTravelIdById(@Param("id") UUID id);
}
