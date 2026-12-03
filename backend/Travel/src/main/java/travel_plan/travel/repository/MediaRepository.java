package travel_plan.travel.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import travel_plan.travel.model.Media;

public interface MediaRepository extends JpaRepository<Media, UUID> {
    List<Media> findByTravelId(UUID travelId);

    Optional<Media> findByImageUrl(String imageUrl);

    void deleteByImageUrl(String imageUrl);

    long countByTravelId(UUID travelId);

    Optional<Media> findByPublicId(String publicId);

}
