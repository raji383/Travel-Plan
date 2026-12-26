package travel_plan.search.client;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import travel_plan.search.dto.response.TravelSummaryDto;

@Component
public class TravelSummaryClient {

    private final RestClient restClient;

    public TravelSummaryClient(RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl("http://travel")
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
                .uri("/api/travels/internal/summaries?ids={ids}", idsParam)
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<List<TravelSummaryDto>>() {});
    }
}
