package travel_plan.feedback.client;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import travel_plan.feedback.client.dto.SubscriptionSnapshot;
import travel_plan.feedback.client.dto.TravelSnapshot;

@Component
public class TravelServiceClient {

    private final RestClient restClient;

    public TravelServiceClient(RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl("http://travel")
                .build();
    }

    public SubscriptionSnapshot getSubscription(
            UUID subscriptionId,
            String userId,
            String role) {

        return restClient.get()
                .uri("/api/subscriptions/{id}", subscriptionId)
                .header("X-Authenticated-User-Id", userId)
                .header("X-Authenticated-Role", role)
                .retrieve()
                .body(SubscriptionSnapshot.class);
    }

    public TravelSnapshot getTravel(UUID travelId, String userId, String role) {
        return restClient.get()
                .uri("/api/travels/{id}", travelId)
                .header("X-Authenticated-User-Id", userId)
                .header("X-Authenticated-Role", role)
                .retrieve()
                .body(TravelSnapshot.class);
    }
}