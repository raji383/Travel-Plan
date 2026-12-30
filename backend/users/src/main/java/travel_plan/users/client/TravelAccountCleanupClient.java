package travel_plan.users.client;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import travel_plan.users.exception.ApiException;

@Component
public class TravelAccountCleanupClient {
    private final RestClient restClient;
    private final String internalToken;

    public TravelAccountCleanupClient(RestClient.Builder builder,
            @Value("${app.internal-token:}") String internalToken) {
        this.restClient = builder.baseUrl("http://travel").build();
        this.internalToken = internalToken;
    }

    public void cleanupManagerTravels(UUID managerId) {
        try {
            restClient.post()
                    .uri("/internal/travels/managers/{managerId}/cleanup", managerId)
                    .header("X-Internal-Token", internalToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException exception) {
            if (exception.getStatusCode().value() == HttpStatus.CONFLICT.value()) {
                throw ApiException.conflict("Cannot delete an account while a travel is in progress");
            }
            throw exception;
        }
    }
}
