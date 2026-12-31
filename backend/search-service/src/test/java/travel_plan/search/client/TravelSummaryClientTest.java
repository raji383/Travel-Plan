package travel_plan.search.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

import travel_plan.search.dto.response.TravelSummaryDto;
import travel_plan.search.model.enums.TravelStatus;

@ExtendWith(MockitoExtension.class)
class TravelSummaryClientTest {

    @Mock private RestClient restClient;
    @Mock private RestClient.RequestHeadersUriSpec requestHeadersUriSpec;
    @Mock private RestClient.RequestHeadersSpec requestHeadersSpec;
    @Mock private RestClient.ResponseSpec responseSpec;

    @Test
    void getTravelSummariesByIdsReturnsEmptyForNullOrEmptyIds() {
        var builder = mock(RestClient.Builder.class);
        when(builder.baseUrl("http://travel:8080")).thenReturn(builder);
        when(builder.build()).thenReturn(restClient);
        var client = new TravelSummaryClient(builder, "internal-test");

        assertThat(client.getTravelSummariesByIds(null)).isEmpty();
        assertThat(client.getTravelSummariesByIds(List.of())).isEmpty();
        verifyNoInteractions(restClient);
        verify(builder).baseUrl("http://travel:8080");
        verify(builder).build();
    }

    @Test
    @SuppressWarnings("unchecked")
    void getTravelSummariesByIdsFetchesSummariesForJoinedIds() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        var expected = List.of(new TravelSummaryDto(firstId, "Trip", LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 10), BigDecimal.TEN, BigDecimal.ZERO,
                TravelStatus.PUBLISHED, 2, "media-url"));

        var builder = mock(RestClient.Builder.class);
        when(builder.baseUrl("http://travel:8080")).thenReturn(builder);
        when(builder.build()).thenReturn(restClient);
        when(restClient.get()).thenReturn(requestHeadersUriSpec);
        when(requestHeadersUriSpec.uri("/internal/travels/summaries?ids={ids}",
                firstId + "," + secondId)).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.header("X-Internal-Token", "internal-test")).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(any(ParameterizedTypeReference.class))).thenReturn(expected);

        var client = new TravelSummaryClient(builder, "internal-test");

        assertThat(client.getTravelSummariesByIds(List.of(firstId, secondId))).isEqualTo(expected);
        verify(requestHeadersUriSpec).uri("/internal/travels/summaries?ids={ids}",
                firstId + "," + secondId);
    }
}
