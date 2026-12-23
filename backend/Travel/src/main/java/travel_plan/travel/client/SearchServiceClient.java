package travel_plan.travel.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import travel_plan.travel.dto.response.PageResponse;
import travel_plan.travel.dto.response.TravelSuggestionDto;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.model.enums.TransportType;

@Component
public class SearchServiceClient {

    private final RestClient restClient;

    public SearchServiceClient(RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl("http://search-service")
                .build();
    }

    public PageResponse<TravelSummaryDto> searchTravels(
            String q, TravelStatus status, LocalDate startDate, LocalDate endDate,
            TransportType transportType, BigDecimal minPrice, BigDecimal maxPrice,
            String sort, int page, int size) {

        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/search/travels")
                        .queryParamIfPresent("q", Optional.ofNullable(q == null || q.isBlank() ? null : q))
                        .queryParamIfPresent("status", Optional.ofNullable(status))
                        .queryParamIfPresent("startDate", Optional.ofNullable(startDate))
                        .queryParamIfPresent("endDate", Optional.ofNullable(endDate))
                        .queryParamIfPresent("transportType", Optional.ofNullable(transportType))
                        .queryParamIfPresent("minPrice", Optional.ofNullable(minPrice))
                        .queryParamIfPresent("maxPrice", Optional.ofNullable(maxPrice))
                        .queryParam("sort", sort)
                        .queryParam("page", page)
                        .queryParam("size", size)
                        .build())
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<PageResponse<TravelSummaryDto>>() {});
    }

    public List<TravelSuggestionDto> getSuggestions(String q) {
        if (q == null || q.isBlank() || q.trim().length() < 2) {
            return List.of();
        }
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/search/suggestions")
                        .queryParam("q", q)
                        .build())
                .retrieve()
                .body(new org.springframework.core.ParameterizedTypeReference<List<TravelSuggestionDto>>() {});
    }
}
