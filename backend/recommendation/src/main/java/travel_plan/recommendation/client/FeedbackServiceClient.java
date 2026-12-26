package travel_plan.recommendation.client;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import travel_plan.recommendation.dto.client.FeedbackSnapshot;

@Component
public class FeedbackServiceClient {

    private static final Logger log = LoggerFactory.getLogger(FeedbackServiceClient.class);

    private final RestClient restClient;

    public FeedbackServiceClient(RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://feedback").build();
    }

    public List<FeedbackSnapshot> getMyFeedback() {
        try {
            List<FeedbackSnapshot> feedback = restClient.get()
                    .uri("/api/feedback/me")
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<FeedbackSnapshot>>() {});

            return feedback == null ? List.of() : feedback;
        } catch (RestClientException exception) {
            log.warn("Feedback service unavailable; continuing without feedback signals", exception);
            return List.of();
        }
    }
}
