package travel_plan.travel.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import travel_plan.travel.model.Accommodation;

public interface AccommodationRepository extends JpaRepository<Accommodation, UUID> {
    @Query("select a.destination.travel.id from Accommodation a where a.id = :id")
    Optional<UUID> findTravelIdById(@Param("id") UUID id);
}
