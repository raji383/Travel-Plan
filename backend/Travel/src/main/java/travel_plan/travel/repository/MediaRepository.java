package travel_plan.travel.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import travel_plan.travel.model.Media;

public interface MediaRepository extends JpaRepository<Media, UUID> {
    interface TravelMedia {
        UUID getTravelId();

        String getMediaUrl();
    }

    List<Media> findByTravelId(UUID travelId);

    List<Media> findByTravelIdOrderByIdAsc(UUID travelId);

    Optional<Media> findByImageUrl(String imageUrl);

    void deleteByImageUrl(String imageUrl);

    long countByTravelId(UUID travelId);

    Optional<Media> findByPublicId(String publicId);

    @Query("""
            select m.travel.id as travelId, m.imageUrl as mediaUrl
            from Media m
            where m.travel.id in :travelIds
            order by m.travel.id, m.id
            """)
    List<TravelMedia> findTravelMediaByTravelIds(@Param("travelIds") Collection<UUID> travelIds);
}
