package travel_plan.travel.search.service;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import travel_plan.travel.search.model.TravelIndexOutboxEntry;

@ExtendWith(MockitoExtension.class)
class TravelIndexOutboxProcessorTest {

    @Mock
    private TravelIndexOutboxClaimService claimService;
    @Mock
    private TravelIndexingService travelIndexingService;
    @Mock
    private TravelIndexInitializer travelIndexInitializer;

    @Test
    void processesAndCompletesSuccessfullyClaimedIndexOperations() {
        var operation = operation(TravelIndexOutboxEntry.Operation.INDEX);
        when(claimService.claimPending()).thenReturn(List.of(operation));
        when(claimService.renew(operation)).thenReturn(true);
        when(claimService.complete(operation)).thenReturn(true);
        TravelIndexOutboxProcessor processor = processor();

        processor.processPending();

        verify(travelIndexingService).index(operation.travelId());
        verify(claimService).complete(operation);
    }

    @Test
    void leavesFailedOperationsRetryable() {
        var operation = operation(TravelIndexOutboxEntry.Operation.INDEX);
        when(claimService.claimPending()).thenReturn(List.of(operation));
        when(claimService.renew(operation)).thenReturn(true);
        doThrow(new IllegalStateException("Elasticsearch unavailable"))
                .when(travelIndexingService).index(operation.travelId());
        TravelIndexOutboxProcessor processor = processor();

        processor.processPending();

        verify(claimService).recordFailure(
                org.mockito.ArgumentMatchers.eq(operation),
                org.mockito.ArgumentMatchers.any(IllegalStateException.class));
    }

    @Test
    void retainsClaimedOperationsWhenElasticsearchIsUnavailable() {
        var operation = operation(TravelIndexOutboxEntry.Operation.DELETE);
        when(claimService.claimPending()).thenReturn(List.of(operation));
        doThrow(new IllegalStateException("offline"))
                .when(travelIndexInitializer).ensureIndex();
        TravelIndexOutboxProcessor processor = processor();

        processor.processPending();

        verify(claimService).recordFailure(
                org.mockito.ArgumentMatchers.eq(operation),
                org.mockito.ArgumentMatchers.any(Exception.class));
        verifyNoInteractions(travelIndexingService);
    }

    @Test
    void doesNotProcessAnOperationWhoseClaimWasLost() {
        var operation = operation(TravelIndexOutboxEntry.Operation.DELETE);
        when(claimService.claimPending()).thenReturn(List.of(operation));
        when(claimService.renew(operation)).thenReturn(false);
        TravelIndexOutboxProcessor processor = processor();

        processor.processPending();

        verifyNoInteractions(travelIndexingService);
    }

    private TravelIndexOutboxProcessor processor() {
        return new TravelIndexOutboxProcessor(claimService, travelIndexingService, travelIndexInitializer);
    }

    private static TravelIndexOutboxClaimService.ClaimedOperation operation(
            TravelIndexOutboxEntry.Operation operation) {
        return new TravelIndexOutboxClaimService.ClaimedOperation(
                UUID.randomUUID(), UUID.randomUUID(), operation, 0, UUID.randomUUID());
    }
}
