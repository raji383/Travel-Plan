package travel_plan.users.client;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class TravelManagerEligibilityClient {
    private final RestClient restClient;
    private final String internalToken;

    public TravelManagerEligibilityClient(RestClient.Builder builder,
            @Value("${app.internal-token:}") String internalToken) {
        this.restClient = builder.baseUrl("http://travel").build();
        this.internalToken = internalToken;
    }

    public boolean hasPublishedTravels(UUID managerId) {
        Boolean eligible = restClient.get()
                .uri("/internal/travels/managers/{managerId}/eligible", managerId)
                .header("X-Internal-Token", internalToken)
                .retrieve()
                .body(Boolean.class);
        return Boolean.TRUE.equals(eligible);
    }
}
