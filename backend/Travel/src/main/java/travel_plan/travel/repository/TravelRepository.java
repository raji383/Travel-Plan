package travel_plan.travel.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import travel_plan.travel.model.Travel;

public interface TravelRepository extends JpaRepository<Travel, UUID> {
}
