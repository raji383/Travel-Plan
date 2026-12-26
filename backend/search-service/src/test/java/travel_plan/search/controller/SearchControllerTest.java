package travel_plan.search.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import travel_plan.search.dto.response.PageResponse;
import travel_plan.search.dto.response.TravelSuggestionDto;
import travel_plan.search.dto.response.TravelSummaryDto;
import travel_plan.search.model.enums.TravelStatus;
import travel_plan.search.model.enums.TransportType;
import travel_plan.search.service.ElasticsearchService;

@ExtendWith(MockitoExtension.class)
class SearchControllerTest {

    @Mock private ElasticsearchService elasticsearchService;
    @InjectMocks private SearchController searchController;

    @Test
    void searchTravelsDelegatesAllFiltersAndReturnsPage() {
        LocalDate startDate = LocalDate.of(2026, 1, 1);
        LocalDate endDate = LocalDate.of(2026, 2, 1);
        List<UUID> ids = List.of(UUID.randomUUID());
        var page = new PageResponse<TravelSummaryDto>(List.of(), 0, 10, 0, 0);

        when(elasticsearchService.search("coast", TravelStatus.PUBLISHED, startDate, endDate,
                TransportType.FLIGHT, new BigDecimal("100"), new BigDecimal("500"), ids, "price-asc", 1, 5))
                .thenReturn(page);

        var response = searchController.searchTravels("coast", TravelStatus.PUBLISHED, startDate, endDate,
                TransportType.FLIGHT, new BigDecimal("100"), new BigDecimal("500"), ids, "price-asc", 1, 5);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(page);
        verify(elasticsearchService).search("coast", TravelStatus.PUBLISHED, startDate, endDate,
                TransportType.FLIGHT, new BigDecimal("100"), new BigDecimal("500"), ids, "price-asc", 1, 5);
    }

    @Test
    void getSuggestionsDelegatesQueryAndReturnsSuggestions() {
        List<TravelSuggestionDto> suggestions = List.of(new TravelSuggestionDto(
                UUID.randomUUID(), "Rabat", TravelSuggestionDto.Type.DESTINATION));
        when(elasticsearchService.suggest("rab")).thenReturn(suggestions);

        var response = searchController.getSuggestions("rab");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(suggestions);
        verify(elasticsearchService).suggest("rab");
    }
}
