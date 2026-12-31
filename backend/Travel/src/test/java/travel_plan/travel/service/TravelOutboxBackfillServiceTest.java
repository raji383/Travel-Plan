package travel_plan.travel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.OutboxEventRepository;
import travel_plan.travel.repository.TravelRepository;

class TravelOutboxBackfillServiceTest {

    private final TravelRepository travelRepository = mock(TravelRepository.class);
    private final OutboxEventRepository outboxEventRepository = mock(OutboxEventRepository.class);
    private final TravelEventOutboxService outboxService = mock(TravelEventOutboxService.class);
    private final TravelOutboxBackfillService service = new TravelOutboxBackfillService(
            travelRepository, outboxEventRepository, outboxService);

    @Test
    void backfillEnqueuesExistingTravelsWithoutOutboxEventAndIsIdempotent() {
        Travel existing = travel(UUID.randomUUID());
        Travel missingIndex = travel(UUID.randomUUID());
        Travel alreadyScheduled = travel(UUID.randomUUID());
        Travel withoutId = new Travel();
        when(travelRepository.findAll())
                .thenReturn(List.of(existing, missingIndex, alreadyScheduled, withoutId));
        when(outboxEventRepository.existsByAggregateIdAndEventType(
                existing.getId(), OutboxEvent.EVENT_TYPE_UPSERTED))
                .thenReturn(false, true);
        when(outboxEventRepository.existsByAggregateIdAndEventType(
                existing.getId(), OutboxEvent.EVENT_TYPE_INDEX_UPSERTED))
                .thenReturn(true);
        when(outboxEventRepository.existsByAggregateIdAndEventType(
                missingIndex.getId(), OutboxEvent.EVENT_TYPE_UPSERTED))
                .thenReturn(true);
        when(outboxEventRepository.existsByAggregateIdAndEventType(
                missingIndex.getId(), OutboxEvent.EVENT_TYPE_INDEX_UPSERTED))
                .thenReturn(false, true);
        when(outboxEventRepository.existsByAggregateIdAndEventType(
                alreadyScheduled.getId(), OutboxEvent.EVENT_TYPE_UPSERTED))
                .thenReturn(true);
        when(outboxEventRepository.existsByAggregateIdAndEventType(
                alreadyScheduled.getId(), OutboxEvent.EVENT_TYPE_INDEX_UPSERTED))
                .thenReturn(true);

        int firstRun = service.backfillExistingTravels();
        int secondRun = service.backfillExistingTravels();

        assertThat(firstRun).isEqualTo(2);
        assertThat(secondRun).isZero();
        verify(outboxService, times(1)).enqueueUpsert(existing);
        verify(outboxService, never()).enqueueSearchIndexUpsert(existing);
        verify(outboxService, never()).enqueueUpsert(missingIndex);
        verify(outboxService, times(1)).enqueueSearchIndexUpsert(missingIndex);
        verify(outboxService, never()).enqueueUpsert(alreadyScheduled);
        verify(outboxService, never()).enqueueSearchIndexUpsert(alreadyScheduled);
        verify(outboxService, never()).enqueueUpsert(withoutId);
    }

    private static Travel travel(UUID id) {
        Travel travel = new Travel();
        travel.setId(id);
        travel.setTitle("Existing");
        return travel;
    }
}
