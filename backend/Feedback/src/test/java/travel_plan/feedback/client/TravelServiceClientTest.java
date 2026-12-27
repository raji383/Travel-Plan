package travel_plan.feedback.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

import travel_plan.feedback.client.dto.SubscriptionSnapshot;
import travel_plan.feedback.client.dto.TravelSnapshot;

@ExtendWith(MockitoExtension.class)
class TravelServiceClientTest {

    @Mock private RestClient restClient;
    @Mock private RestClient.RequestHeadersUriSpec requestHeadersUriSpec;
    @Mock private RestClient.RequestHeadersSpec requestHeadersSpec;
    @Mock private RestClient.ResponseSpec responseSpec;

    @Test
    void getSubscriptionReturnsSnapshot() {
        var subscriptionId = UUID.randomUUID();
        var userId = "user-1";
        var role = "TRAVELER";
        var expected = new SubscriptionSnapshot(
                UUID.randomUUID(), UUID.randomUUID(), userId, "CONFIRMED", Instant.now());

        var builder = mock(RestClient.Builder.class);
        when(builder.baseUrl("http://travel")).thenReturn(builder);
        when(builder.build()).thenReturn(restClient);

        when(restClient.get()).thenReturn(requestHeadersUriSpec);
        when(requestHeadersUriSpec.uri("/api/subscriptions/{id}", subscriptionId)).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Authenticated-User-Id", userId)).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Authenticated-Role", role)).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Internal-Gateway-Secret", "gateway-test")).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(SubscriptionSnapshot.class)).thenReturn(expected);

        var client = new TravelServiceClient(builder, "gateway-test");
        var result = client.getSubscription(subscriptionId, userId, role);

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void getTravelReturnsSnapshot() {
        var travelId = UUID.randomUUID();
        var userId = "user-1";
        var role = "TRAVELER";
        var expected = new TravelSnapshot(
                travelId, "Trip", null, null, "COMPLETED", "organizer");

        var builder = mock(RestClient.Builder.class);
        when(builder.baseUrl("http://travel")).thenReturn(builder);
        when(builder.build()).thenReturn(restClient);

        when(restClient.get()).thenReturn(requestHeadersUriSpec);
        when(requestHeadersUriSpec.uri("/api/travels/{id}", travelId)).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Authenticated-User-Id", userId)).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Authenticated-Role", role)).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Internal-Gateway-Secret", "gateway-test")).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(TravelSnapshot.class)).thenReturn(expected);

        var client = new TravelServiceClient(builder, "gateway-test");
        var result = client.getTravel(travelId, userId, role);

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void getManagerTravelIdsReturnsOwnedTravelIds() {
        var managerId = "manager-1";
        var userId = "manager-user-1";
        var role = "TRAVEL_MANAGER";
        var expected = List.of(UUID.randomUUID(), UUID.randomUUID());

        var builder = mock(RestClient.Builder.class);
        when(builder.baseUrl("http://travel")).thenReturn(builder);
        when(builder.build()).thenReturn(restClient);

        when(restClient.get()).thenReturn(requestHeadersUriSpec);
        when(requestHeadersUriSpec.uri("/api/travels/internal/managers/{managerId}/travels", managerId))
                .thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Authenticated-User-Id", userId)).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Authenticated-Role", role)).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Internal-Gateway-Secret", "gateway-test")).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(ArgumentMatchers.<ParameterizedTypeReference<List<UUID>>>any()))
                .thenReturn(expected);

        var client = new TravelServiceClient(builder, "gateway-test");
        var result = client.getManagerTravelIds(managerId, userId, role);

        assertThat(result).isEqualTo(expected);
        verify(requestHeadersUriSpec)
                .uri("/api/travels/internal/managers/{managerId}/travels", managerId);
        verify(requestHeadersSpec).header("X-Authenticated-User-Id", userId);
        verify(requestHeadersSpec).header("X-Authenticated-Role", role);
    }
}
