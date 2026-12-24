
package travel_plan.feedback.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import travel_plan.feedback.model.Feedback;

@Repository
public interface FeedbackRepository extends JpaRepository<Feedback, UUID> {

    boolean existsByTravelIdAndTravelerId(UUID travelId, String travelerId);

    boolean existsBySubscriptionId(UUID subscriptionId);

    List<Feedback> findAllByTravelIdOrderByCreatedAtDesc(UUID travelId);

    List<Feedback> findAllByOrderByCreatedAtDesc();

    List<Feedback> findAllByTravelerIdOrderByCreatedAtDesc(String travelerId);

    List<Feedback> findAllByTravelIdInOrderByCreatedAtDesc(List<UUID> travelIds);

    List<Feedback> findAllByTravelIdAndTravelerId(UUID travelId, String travelerId);

}
