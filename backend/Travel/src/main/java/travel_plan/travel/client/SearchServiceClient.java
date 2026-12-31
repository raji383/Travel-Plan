package travel_plan.travel.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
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
    private final String internalToken;

    public SearchServiceClient(RestClient.Builder builder,
            @Value("${INTERNAL_TOKEN:}") String internalToken) {
        this.internalToken = internalToken;
        this.restClient = builder
                .baseUrl("http://search-service:8085")
                .defaultHeader("X-Internal-Token", internalToken)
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

    public PageResponse<TravelSummaryDto> searchTravelsByIds(
            List<UUID> travelIds,
            String q, TravelStatus status, LocalDate startDate, LocalDate endDate,
            TransportType transportType, BigDecimal minPrice, BigDecimal maxPrice,
            String sort, int page, int size) {

        if (travelIds == null || travelIds.isEmpty()) {
            return new PageResponse<>(List.of(), page, size, 0, 0);
        }
        String idsParam = travelIds.stream()
                .map(UUID::toString)
                .collect(java.util.stream.Collectors.joining(","));

        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/search/travels")
                        .queryParam("travelIds", idsParam)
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
