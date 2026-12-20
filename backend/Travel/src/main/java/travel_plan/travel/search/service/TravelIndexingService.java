package travel_plan.travel.search.service;

import java.util.UUID;

import org.springframework.stereotype.Service;

import travel_plan.travel.repository.TravelDocumentRepository;


@Service
public class TravelIndexingService {

    private final TravelDocumentLoader travelDocumentLoader;
    private final TravelDocumentRepository travelDocumentRepository;

    public TravelIndexingService(
            TravelDocumentLoader travelDocumentLoader,
            TravelDocumentRepository travelDocumentRepository) {
        this.travelDocumentLoader = travelDocumentLoader;
        this.travelDocumentRepository = travelDocumentRepository;
    }

    public void index(UUID travelId) {
        travelDocumentLoader.load(travelId)
                .ifPresentOrElse(
                        travelDocumentRepository::save,
                        () -> travelDocumentRepository.deleteById(travelId));
    }

    public void delete(UUID travelId) {
        travelDocumentRepository.deleteById(travelId);
    }

}
