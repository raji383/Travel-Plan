package travel_plan.travel.client;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import travel_plan.travel.search.TravelIndexDocument;
import travel_plan.travel.exceptions.ApiException;

@Component
public class SearchIndexingClient {

    private final RestClient restClient;

    public SearchIndexingClient(RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl("http://search-service")
                .build();
    }

    public void indexTravel(UUID travelId, TravelIndexDocument document) {
        try {
            restClient.post()
                    .uri("/api/index/travels/{id}", travelId)
                    .body(document)
                    .retrieve()
                    .onStatus(status -> status.isError(), (req, res) -> {
                        throw new ApiException(
                                java.net.HttpURLConnection.HTTP_BAD_GATEWAY,
                                "Search service indexing failed: " + res.getStatusCode());
                    })
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            throw new ApiException(
                    java.net.HttpURLConnection.HTTP_BAD_GATEWAY,
                    "Search service unavailable: " + exception.getMessage());
        }
    }

    public void deleteTravelFromIndex(UUID travelId) {
        try {
            restClient.delete()
                    .uri("/api/index/travels/{id}", travelId)
                    .retrieve()
                    .onStatus(status -> status.isError(), (req, res) -> {
                        throw new ApiException(
                                java.net.HttpURLConnection.HTTP_BAD_GATEWAY,
                                "Search service deletion failed: " + res.getStatusCode());
                    })
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            throw new ApiException(
                    java.net.HttpURLConnection.HTTP_BAD_GATEWAY,
                    "Search service unavailable: " + exception.getMessage());
        }
    }
}
