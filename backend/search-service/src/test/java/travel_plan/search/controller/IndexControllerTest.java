package travel_plan.search.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import travel_plan.search.document.TravelDocument;
import travel_plan.search.service.ElasticsearchService;

@ExtendWith(MockitoExtension.class)
class IndexControllerTest {

    @Mock private ElasticsearchService elasticsearchService;
    @InjectMocks private IndexController indexController;

    @Test
    void indexTravelIndexesMatchingDocument() {
        UUID id = UUID.randomUUID();
        TravelDocument document = new TravelDocument();
        document.setId(id);

        var response = indexController.indexTravel(id, document);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(elasticsearchService).index(document);
    }

    @Test
    void indexTravelRejectsMismatchedDocumentId() {
        TravelDocument document = new TravelDocument();
        document.setId(UUID.randomUUID());

        var response = indexController.indexTravel(UUID.randomUUID(), document);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(elasticsearchService);
    }

    @Test
    void indexTravelAllowsNullDocument() {
        var response = indexController.indexTravel(UUID.randomUUID(), null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(elasticsearchService).index(null);
    }

    @Test
    void deleteTravelDelegatesToService() {
        UUID id = UUID.randomUUID();

        var response = indexController.deleteTravel(id);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(elasticsearchService).delete(id);
    }

    @Test
    void reindexReturnsAcceptedAndTriggersReindex() {
        var response = indexController.reindex();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        verify(elasticsearchService).reindex();
    }
}
