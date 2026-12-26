package travel_plan.recommendation.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.events.TravelDeletedEvent;
import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
import travel_plan.recommendation.dto.response.PopularDestinationResponse;
import travel_plan.recommendation.repository.TravelGraphRepository;

@Service
@RequiredArgsConstructor
public class TravelGraphService {

    private final TravelGraphRepository travelGraphRepository;

    public void upsertTravel(TravelUpsertedEvent event) {
        travelGraphRepository.upsertTravel(event);
    }

    public void deleteTravel(TravelDeletedEvent event) {
        travelGraphRepository.deleteTravel(event.travelId());
    }

    public List<TravelAttributes> findCandidates(LocalDate today, int limit) {
        return travelGraphRepository.findCandidates(today, limit);
    }

    public List<TravelAttributes> findByIds(Collection<UUID> ids) {
        return travelGraphRepository.findByIds(ids);
    }

    public List<PopularDestinationResponse> getPopularDestinations() {
        return travelGraphRepository.findPopularDestinations();
    }

    public void subscribeTraveler(String travelerId, UUID travelId, Instant subscribedAt) {
        travelGraphRepository.subscribeTraveler(travelerId, travelId, subscribedAt);
    }

    public void unsubscribeTraveler(String travelerId, UUID travelId) {
        travelGraphRepository.unsubscribeTraveler(travelerId, travelId);
    }

    public void participateTraveler(String travelerId, UUID travelId, Instant participatedAt) {
        travelGraphRepository.participateTraveler(travelerId, travelId, participatedAt);
    }

    public void unparticipateTraveler(String travelerId, UUID travelId) {
        travelGraphRepository.unparticipateTraveler(travelerId, travelId);
    }

    public void rateTravel(String travelerId, UUID travelId, int rating, Instant ratedAt) {
        travelGraphRepository.rateTravel(travelerId, travelId, rating, ratedAt);
    }

    public void unrateTravel(String travelerId, UUID travelId) {
        travelGraphRepository.unrateTravel(travelerId, travelId);
    }
}
