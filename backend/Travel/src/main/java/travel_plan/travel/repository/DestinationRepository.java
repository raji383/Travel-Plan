package travel_plan.travel.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import travel_plan.travel.model.Destination;

public interface DestinationRepository extends JpaRepository<Destination, UUID> {
    interface TravelCount {
        UUID getTravelId();

        long getTotal();
    }

    @Query("select d.travel.id from Destination d where d.id = :id")
    Optional<UUID> findTravelIdById(@Param("id") UUID id);

    @Query("""
            select d.travel.id as travelId, count(d) as total
            from Destination d
            where d.travel.id in :ids
            group by d.travel.id
            """)
    List<TravelCount> countByTravelIds(@Param("ids") Collection<UUID> ids);
}
