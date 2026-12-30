package travel_plan.reports.client;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class TravelServiceClient {

    private final RestClient restClient;
    private final String internalToken;

    public TravelServiceClient(
            RestClient.Builder builder,
            @Value("${INTERNAL_TOKEN:}") String internalToken) {

        this.internalToken = internalToken;

        this.restClient = builder
                .baseUrl("http://travel")
                .build();
    }

    public List<UUID> getManagerTravelIds(String managerId) {

        List<UUID> travelIds = restClient.get()
                .uri("/internal/travels/managers/{managerId}/travel-ids", managerId)
                .header("X-Internal-Token", internalToken)
                .retrieve()
                .body(new ParameterizedTypeReference<List<UUID>>() {});

        return travelIds == null ? List.of() : travelIds;
    }
}