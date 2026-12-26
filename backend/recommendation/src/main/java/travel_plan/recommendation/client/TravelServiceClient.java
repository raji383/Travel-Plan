package travel_plan.recommendation.client;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import travel_plan.recommendation.dto.client.SubscriptionSnapshot;

@Component
public class TravelServiceClient {

    private static final Logger log = LoggerFactory.getLogger(TravelServiceClient.class);

    private final RestClient restClient;

    public TravelServiceClient(RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://travel").build();
    }

    public List<SubscriptionSnapshot> getMySubscriptions() {
        try {
            List<SubscriptionSnapshot> subscriptions = restClient.get()
                    .uri("/api/subscriptions/me")
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<SubscriptionSnapshot>>() {});

            return subscriptions == null ? List.of() : subscriptions;
        } catch (RestClientException exception) {
            log.warn("Travel service unavailable; continuing without trip history", exception);
            return List.of();
        }
    }
}
