package travel_plan.travel.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import travel_plan.travel.dto.response.TravelSuggestionDto;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.service.TravelService;

@ExtendWith(MockitoExtension.class)
class TravelControllerSearchDelegationTest {

    @Mock private TravelService travelService;
    @InjectMocks private TravelController travelController;

    @Test
    void getSuggestionsDelegatesToService() {
        List<TravelSuggestionDto> suggestions = List.of(new TravelSuggestionDto(
                UUID.randomUUID(), "Rabat", TravelSuggestionDto.Type.DESTINATION));
        when(travelService.getSuggestions("rab")).thenReturn(suggestions);

        assertThat(travelController.getSuggestions("rab").getBody()).isEqualTo(suggestions);
        verify(travelService).getSuggestions("rab");
    }

    @Test
    void getTravelSummariesDelegatesToService() {
        List<UUID> ids = List.of(UUID.randomUUID());
        List<TravelSummaryDto> summaries = List.of();
        when(travelService.getTravelSummariesByIds(ids)).thenReturn(summaries);

        assertThat(new InternalTravelSummaryController(travelService).getTravelSummaries(ids).getBody()).isSameAs(summaries);
        verify(travelService).getTravelSummariesByIds(ids);
    }
}
