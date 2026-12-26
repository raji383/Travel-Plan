package travel_plan.travel.client;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import travel_plan.travel.dto.response.PopularDestinationResponse;

/**
 * Client for delegating read-only recommendation queries to the Recommendation
 * Service. Travel Service owns business data in PostgreSQL and publishes events
 * via its outbox, but the recommendation graph (Neo4j) is owned exclusively by
 * the Recommendation Service.
 */
@Component
public class RecommendationServiceClient {

    private static final Logger log = LoggerFactory.getLogger(RecommendationServiceClient.class);

    private final RestClient restClient;

    public RecommendationServiceClient(RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://recommendation").build();
    }

    public List<PopularDestinationResponse> getPopularDestinations() {
        try {
            List<PopularDestinationResponse> destinations = restClient.get()
                    .uri("/api/recommendations/destinations/popular")
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<PopularDestinationResponse>>() {});

            return destinations == null ? List.of() : destinations;
        } catch (RestClientException exception) {
            log.warn("Recommendation service unavailable; returning empty popular destinations", exception);
            return List.of();
        }
    }
}
