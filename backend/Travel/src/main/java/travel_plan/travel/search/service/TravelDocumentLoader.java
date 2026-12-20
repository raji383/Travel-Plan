
package travel_plan.travel.search.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.DestinationRepository;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.document.TravelDocument;
import travel_plan.travel.search.mapper.TravelDocumentMapper;

@Service
public class TravelDocumentLoader {

    private final TravelRepository travelRepository;
    private final DestinationRepository destinationRepository;
    private final TravelDocumentMapper travelDocumentMapper;

    public TravelDocumentLoader(
            TravelRepository travelRepository,
            DestinationRepository destinationRepository,
            TravelDocumentMapper travelDocumentMapper) {
        this.travelRepository = travelRepository;
        this.destinationRepository = destinationRepository;
        this.travelDocumentMapper = travelDocumentMapper;
    }

    @Transactional(readOnly = true)
    public Optional<TravelDocument> load(UUID travelId) {
        Optional<Travel> travel = travelRepository.findDetailById(travelId);

        if (travel.isEmpty()) {
            return Optional.empty();
        }

        // Load each collection separately to avoid fetching multiple bags together.
        // The persistence context reuses the same managed Travel and Destination instances.
        travelRepository.findWithTransportationsById(travelId);
        destinationRepository.findWithActivitiesByTravelId(travelId);
        destinationRepository.findWithAccommodationsByTravelId(travelId);

        return Optional.of(travelDocumentMapper.toDocument(travel.get()));
    }
}
