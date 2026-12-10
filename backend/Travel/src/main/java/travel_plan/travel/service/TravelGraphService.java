package travel_plan.travel.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.response.PopularDestinationResponse;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.TravelGraphRepository;

@Service
@RequiredArgsConstructor
public class TravelGraphService {
    private final TravelGraphRepository travelGraphRepository;

    public void syncTravel(Travel travel) {
        travelGraphRepository.syncTravel(travel);
    }

    public void deleteTravel(UUID travelId) {
        travelGraphRepository.deleteTravel(travelId);
    }

    public List<PopularDestinationResponse> getPopularDestinations() {
        return travelGraphRepository.findPopularDestinations();
    }
}
