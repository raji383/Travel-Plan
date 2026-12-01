package travel_plan.travel.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import travel_plan.travel.model.Activity;

public interface ActivityRepository extends JpaRepository<Activity, UUID> {
    
}
