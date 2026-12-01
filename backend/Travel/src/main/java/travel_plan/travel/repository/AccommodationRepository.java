package travel_plan.travel.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import travel_plan.travel.model.Accommodation;

public interface AccommodationRepository  extends JpaRepository<Accommodation, UUID> {
    
}
