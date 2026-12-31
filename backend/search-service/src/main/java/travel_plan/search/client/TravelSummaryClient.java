package travel_plan.search.client;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.beans.factory.annotation.Value;

import travel_plan.search.document.TravelDocument;
import travel_plan.search.dto.response.TravelSummaryDto;

@Component
public class TravelSummaryClient {

    private final RestClient restClient;
    private final String internalToken;

    public TravelSummaryClient(RestClient.Builder builder, @Value("${INTERNAL_TOKEN:}") String internalToken) {
        this.internalToken = internalToken;
        this.restClient = builder
                .baseUrl("http://travel:8080")
                .build();
    }

    public List<TravelSummaryDto> getTravelSummariesByIds(List<UUID> travelIds) {
        if (travelIds == null || travelIds.isEmpty()) {
            return List.of();
        }
        String idsParam = String.join(",", travelIds.stream()
                .map(UUID::toString)
                .toList());

        return restClient.get()
                .uri("/internal/travels/summaries?ids={ids}", idsParam)
                .header("X-Internal-Token", internalToken)
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<List<TravelSummaryDto>>() {});
    }

    public List<TravelDocument> getAllTravelDocuments() {
        List<TravelDocument> documents = restClient.get()
                .uri("/internal/travels/index-documents")
                .header("X-Internal-Token", internalToken)
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<List<TravelDocument>>() {});
        return documents == null ? List.of() : documents;
    }
}
