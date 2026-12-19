package travel_plan.travel.search.service;

import java.time.Instant;

import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.search.model.TravelIndexOutboxEntry;
import travel_plan.travel.search.repository.TravelIndexOutboxRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class TravelIndexOutboxProcessor {

    private final TravelIndexOutboxRepository outboxRepository;
    private final TravelIndexingService travelIndexingService;
    private final TravelIndexInitializer travelIndexInitializer;

    @Scheduled(fixedDelayString = "${travel.elasticsearch.outbox-poll-delay:5000}")
    @Transactional
    public void processPending() {
        var pending = outboxRepository.lockPending(Instant.now(), PageRequest.of(0, 50));
        if (pending.isEmpty()) {
            return;
        }
        try {
            travelIndexInitializer.ensureIndex();
        } catch (Exception exception) {
            log.warn("Elasticsearch is unavailable; pending travel indexing events will be retried", exception);
            return;
        }
        for (TravelIndexOutboxEntry entry : pending) {
            try {
                if (entry.getOperation() == TravelIndexOutboxEntry.Operation.DELETE) {
                    travelIndexingService.delete(entry.getTravelId());
                } else {
                    travelIndexingService.index(entry.getTravelId());
                }
                outboxRepository.delete(entry);
            } catch (Exception exception) {
                entry.recordFailure(exception);
                log.error("Elasticsearch {} failed for travel {}; retry {} scheduled",
                        entry.getOperation(), entry.getTravelId(), entry.getAttempts(), exception);
            }
        }
    }
}
