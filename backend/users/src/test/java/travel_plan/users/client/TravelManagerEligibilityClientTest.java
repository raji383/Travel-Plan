package travel_plan.users.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class TravelManagerEligibilityClientTest {

    @Test
    void checksEligibilityThroughTheTravelInternalEndpoint() {
        UUID managerId = UUID.randomUUID();
        RestClient.Builder builder = mock(RestClient.Builder.class);
        RestClient restClient = mock(RestClient.class);
        RestClient.RequestHeadersUriSpec request = mock(RestClient.RequestHeadersUriSpec.class);
        RestClient.RequestHeadersSpec headers = mock(RestClient.RequestHeadersSpec.class);
        RestClient.ResponseSpec response = mock(RestClient.ResponseSpec.class);

        when(builder.baseUrl("http://travel")).thenReturn(builder);
        when(builder.build()).thenReturn(restClient);
        when(restClient.get()).thenReturn(request);
        when(request.uri("/internal/travels/managers/{managerId}/eligible", managerId)).thenReturn(headers);
        when(headers.header("X-Internal-Token", "test-token")).thenReturn(headers);
        when(headers.retrieve()).thenReturn(response);
        when(response.body(Boolean.class)).thenReturn(true);

        var client = new TravelManagerEligibilityClient(builder, "test-token");

        assertThat(client.hasPublishedTravels(managerId)).isTrue();
        verify(request).uri("/internal/travels/managers/{managerId}/eligible", managerId);
        verify(headers).header("X-Internal-Token", "test-token");
    }
}
