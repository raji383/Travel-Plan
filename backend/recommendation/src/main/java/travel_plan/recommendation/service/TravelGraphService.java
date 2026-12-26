package travel_plan.recommendation.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.events.TravelDeletedEvent;
import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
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
}
