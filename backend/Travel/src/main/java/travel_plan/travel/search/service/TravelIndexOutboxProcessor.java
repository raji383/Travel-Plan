package travel_plan.travel.search.service;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.search.model.TravelIndexOutboxEntry;

@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "travel.elasticsearch.outbox", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TravelIndexOutboxProcessor {

    private final TravelIndexOutboxClaimService claimService;
    private final TravelIndexingService travelIndexingService;
    private final TravelIndexInitializer travelIndexInitializer;

    @Scheduled(fixedDelayString = "${travel.elasticsearch.outbox.poll-delay:5000}")
    public void processPending() {
        List<TravelIndexOutboxClaimService.ClaimedOperation> operations = claimService.claimPending();
        if (operations.isEmpty()) {
            return;
        }

        try {
            travelIndexInitializer.ensureIndex();
        } catch (Exception exception) {
            log.warn("Elasticsearch is unavailable; claimed travel events will be retried", exception);
            operations.forEach(operation -> claimService.recordFailure(operation, exception));
            return;
        }

        for (TravelIndexOutboxClaimService.ClaimedOperation operation : operations) {
            if (!claimService.renew(operation)) {
                log.warn("Travel index claim expired before processing; entry {} will be reclaimed", operation.id());
                continue;
            }

            try {
                if (operation.operation() == TravelIndexOutboxEntry.Operation.DELETE) {
                    travelIndexingService.delete(operation.travelId());
                } else {
                    travelIndexingService.index(operation.travelId());
                }
                if (!claimService.complete(operation)) {
                    log.warn("Could not complete stale travel index claim {}", operation.id());
                }
            } catch (Exception exception) {
                if (!claimService.recordFailure(operation, exception)) {
                    log.warn("Could not record failure for stale travel index claim {}", operation.id());
                }
                log.error("Elasticsearch {} failed for travel {}; retry scheduled",
                        operation.operation(), operation.travelId(), exception);
            }
        }
    }
}
