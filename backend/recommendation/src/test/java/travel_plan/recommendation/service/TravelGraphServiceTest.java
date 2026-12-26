package travel_plan.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.recommendation.dto.TravelAttributes;
import travel_plan.recommendation.dto.events.TravelDeletedEvent;
import travel_plan.recommendation.dto.events.TravelUpsertedEvent;
import travel_plan.recommendation.repository.TravelGraphRepository;

class TravelGraphServiceTest {

    private final TravelGraphRepository repository = mock(TravelGraphRepository.class);
    private final TravelGraphService service = new TravelGraphService(repository);

    @Test
    void delegatesUpsertAndDelete() {
        TravelUpsertedEvent upsert = new TravelUpsertedEvent(
                UUID.randomUUID(), "TRAVEL_UPSERTED", null, UUID.randomUUID(),
                "Trip", "PUBLISHED", null, null, null, "MAD", 3,
                List.of(), List.of());
        TravelDeletedEvent delete = new TravelDeletedEvent(
                UUID.randomUUID(), "TRAVEL_DELETED", null, UUID.randomUUID());

        service.upsertTravel(upsert);
        service.deleteTravel(delete);

        verify(repository).upsertTravel(upsert);
        verify(repository).deleteTravel(delete.travelId());
    }

    @Test
    void delegatesLookups() {
        LocalDate today = LocalDate.of(2026, 12, 26);
        UUID id = UUID.randomUUID();
        TravelAttributes attributes = new TravelAttributes(
                id, "Trip", "PUBLISHED", today, today.plusDays(3),
                null, "MAD", 4, List.of(), List.of(), List.of(), List.of(),
                0, 0, 0);
        when(repository.findCandidates(today, 20)).thenReturn(List.of(attributes));
        when(repository.findByIds(List.of(id))).thenReturn(List.of(attributes));

        assertThat(service.findCandidates(today, 20)).containsExactly(attributes);
        assertThat(service.findByIds(List.of(id))).containsExactly(attributes);
    }
}
