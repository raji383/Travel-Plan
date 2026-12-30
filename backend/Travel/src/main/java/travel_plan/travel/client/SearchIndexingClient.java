package travel_plan.travel.client;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import travel_plan.travel.search.TravelIndexDocument;
import travel_plan.travel.exceptions.ApiException;

@Component
public class SearchIndexingClient {

    private final RestClient restClient;
    private final String internalToken;

    public SearchIndexingClient(RestClient.Builder builder, @Value("${INTERNAL_TOKEN:}") String internalToken) {
        this.internalToken = internalToken;
        this.restClient = builder
                .baseUrl("http://search-service")
                .build();
    }

    @Async
    public void indexTravel(UUID travelId, TravelIndexDocument document) {
        try {
            restClient.post()
                    .uri("/api/index/travels/{id}", travelId)
                    .header("X-Internal-Token", internalToken)
                    .body(document)
                    .retrieve()
                    .onStatus(status -> status.isError(), (req, res) -> {
                        throw new ApiException(
                                HttpStatus.BAD_GATEWAY,
                                "Search service indexing failed: " + res.getStatusCode());
                    })
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Search service unavailable: " + exception.getMessage());
        }
    }

    public void deleteTravelFromIndex(UUID travelId) {
        try {
            restClient.delete()
                    .uri("/api/index/travels/{id}", travelId)
                    .header("X-Internal-Token", internalToken)
                    .retrieve()
                    .onStatus(status -> status.isError(), (req, res) -> {
                        throw new ApiException(
                                HttpStatus.BAD_GATEWAY,
                                "Search service deletion failed: " + res.getStatusCode());
                    })
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Search service unavailable: " + exception.getMessage());
        }
    }
}
