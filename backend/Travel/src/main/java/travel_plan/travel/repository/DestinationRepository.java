package travel_plan.travel.repository;

import java.util.UUID;


import org.springframework.data.jpa.repository.JpaRepository;

import travel_plan.travel.model.Destination;

public interface DestinationRepository extends JpaRepository<Destination, UUID> {
    
}
