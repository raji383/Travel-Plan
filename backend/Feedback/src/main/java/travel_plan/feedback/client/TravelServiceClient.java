package travel_plan.feedback.client;

import java.util.List;
import java.util.UUID;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.client.RestClient;

import travel_plan.feedback.client.dto.SubscriptionSnapshot;
import travel_plan.feedback.client.dto.TravelSnapshot;
import travel_plan.feedback.client.dto.ManagerTravelSummary;

@Component
public class TravelServiceClient {

    private final RestClient restClient;
    private final String gatewaySecret;
    private final String internalToken;

    @Autowired
    public TravelServiceClient(RestClient.Builder builder,
            @Value("${internal.gateway.secret:${INTERNAL_GATEWAY_SECRET:}}") String gatewaySecret,
            @Value("${INTERNAL_TOKEN:}") String internalToken) {
        this.gatewaySecret = gatewaySecret;
        this.internalToken = internalToken;
        this.restClient = builder
                .baseUrl("http://travel")
                .build();
    }

    public TravelServiceClient(RestClient.Builder builder, String gatewaySecret) {
        this(builder, gatewaySecret, "");
    }

    public SubscriptionSnapshot getSubscription(
            UUID subscriptionId,
            String userId,
            String role) {

        return restClient.get()
                .uri("/api/subscriptions/{id}", subscriptionId)
                .header("X-Authenticated-User-Id", userId)
                .header("X-Authenticated-Role", role)
                .header("X-Internal-Gateway-Secret", gatewaySecret)
                .retrieve()
                .body(SubscriptionSnapshot.class);
    }

    public TravelSnapshot getTravel(UUID travelId, String userId, String role) {
        return restClient.get()
                .uri("/api/travels/{id}", travelId)
                .header("X-Authenticated-User-Id", userId)
                .header("X-Authenticated-Role", role)
                .header("X-Internal-Gateway-Secret", gatewaySecret)
                .retrieve()
                .body(TravelSnapshot.class);
    }

    public List<UUID> getManagerTravelIds(String managerId) {
        List<UUID> travelIds = restClient.get()
                .uri("/internal/travels/managers/{managerId}/travel-ids", managerId)
                .header("X-Internal-Token", internalToken)
                .retrieve()
                .body(new ParameterizedTypeReference<List<UUID>>() {});

        return travelIds == null ? List.of() : travelIds;
    }

    public List<ManagerTravelSummary> getTravelSummaries(List<UUID> ids) {
        List<ManagerTravelSummary> summaries = restClient.get()
                .uri(uriBuilder -> uriBuilder.path("/internal/travels/summaries")
                        .queryParam("ids", ids.toArray()).build())
                .header("X-Internal-Token", internalToken)
                .retrieve()
                .body(new ParameterizedTypeReference<List<ManagerTravelSummary>>() {});
        return summaries == null ? List.of() : summaries;
    }
}
