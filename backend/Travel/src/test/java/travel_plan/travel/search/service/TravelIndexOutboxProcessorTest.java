package travel_plan.travel.search.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import travel_plan.travel.search.model.TravelIndexOutboxEntry;
import travel_plan.travel.search.repository.TravelIndexOutboxRepository;

@ExtendWith(MockitoExtension.class)
class TravelIndexOutboxProcessorTest {

    @Mock
    private TravelIndexOutboxRepository outboxRepository;
    @Mock
    private TravelIndexingService travelIndexingService;
    @Mock
    private TravelIndexInitializer travelIndexInitializer;

    @Test
    void processesAndRemovesSuccessfulIndexRequests() {
        UUID travelId = UUID.randomUUID();
        TravelIndexOutboxEntry entry = TravelIndexOutboxEntry.index(travelId);
        when(outboxRepository.lockPending(org.mockito.ArgumentMatchers.any(Instant.class),
                org.mockito.ArgumentMatchers.any(PageRequest.class)))
                .thenReturn(List.of(entry));
        TravelIndexOutboxProcessor processor = new TravelIndexOutboxProcessor(
                outboxRepository, travelIndexingService, travelIndexInitializer);

        processor.processPending();

        verify(travelIndexingService).index(travelId);
        verify(outboxRepository).delete(entry);
    }

    @Test
    void retainsFailedIndexRequestsAndRecordsRetryInformation() {
        UUID travelId = UUID.randomUUID();
        TravelIndexOutboxEntry entry = TravelIndexOutboxEntry.index(travelId);
        when(outboxRepository.lockPending(org.mockito.ArgumentMatchers.any(Instant.class),
                org.mockito.ArgumentMatchers.any(PageRequest.class)))
                .thenReturn(List.of(entry));
        doThrow(new IllegalStateException("Elasticsearch unavailable"))
                .when(travelIndexingService).index(travelId);
        TravelIndexOutboxProcessor processor = new TravelIndexOutboxProcessor(
                outboxRepository, travelIndexingService, travelIndexInitializer);

        processor.processPending();

        assertThat(entry.getAttempts()).isEqualTo(1);
        assertThat(entry.getLastError()).contains("Elasticsearch unavailable");
        assertThat(entry.getNextAttemptAt()).isNotNull();
        verify(outboxRepository, never()).delete(entry);
    }

    @Test
    void leavesPendingRequestsUntouchedWhenElasticsearchIsUnavailable() {
        TravelIndexOutboxEntry entry = TravelIndexOutboxEntry.index(UUID.randomUUID());
        when(outboxRepository.lockPending(org.mockito.ArgumentMatchers.any(Instant.class),
                org.mockito.ArgumentMatchers.any(PageRequest.class)))
                .thenReturn(List.of(entry));
        org.mockito.Mockito.doThrow(new IllegalStateException("offline"))
                .when(travelIndexInitializer).ensureIndex();
        TravelIndexOutboxProcessor processor = new TravelIndexOutboxProcessor(
                outboxRepository, travelIndexingService, travelIndexInitializer);

        processor.processPending();

        verify(outboxRepository).lockPending(org.mockito.ArgumentMatchers.any(Instant.class),
                org.mockito.ArgumentMatchers.any(PageRequest.class));
        verifyNoMoreInteractions(outboxRepository);
        verifyNoInteractions(travelIndexingService);
    }
}
