package travel_plan.travel.search.service;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import travel_plan.travel.repository.TravelDocumentRepository;
import travel_plan.travel.search.document.TravelDocument;

@ExtendWith(MockitoExtension.class)
class TravelIndexingServiceTest {

    @Mock
    private TravelDocumentLoader travelDocumentLoader;
    @Mock
    private TravelDocumentRepository travelDocumentRepository;

    @Test
    void savesLoadedTravelDocuments() {
        UUID travelId = UUID.randomUUID();
        TravelDocument document = new TravelDocument();
        document.setId(travelId);
        when(travelDocumentLoader.load(travelId)).thenReturn(Optional.of(document));
        TravelIndexingService service = new TravelIndexingService(
                travelDocumentLoader, travelDocumentRepository);

        service.index(travelId);

        verify(travelDocumentRepository).save(document);
    }

    @Test
    void removesAnExistingDocumentWhenItsPostgresTravelIsGone() {
        UUID travelId = UUID.randomUUID();
        when(travelDocumentLoader.load(travelId)).thenReturn(Optional.empty());
        TravelIndexingService service = new TravelIndexingService(
                travelDocumentLoader, travelDocumentRepository);

        service.index(travelId);

        verify(travelDocumentRepository).deleteById(travelId);
    }
}
