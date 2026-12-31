package travel_plan.travel.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.model.OutboxEvent;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.OutboxEventRepository;
import travel_plan.travel.repository.TravelRepository;

/**
 * Initial synchronization for travels that existed before the outbox was
 * introduced. Skips travels that already have an upsert event, so repeated
 * executions are idempotent.
 */
@Service
@RequiredArgsConstructor
public class TravelOutboxBackfillService {

    private final TravelRepository travelRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final TravelEventOutboxService travelEventOutboxService;

    @Transactional
    public int backfillExistingTravels() {
        int created = 0;
        for (Travel travel : travelRepository.findAll()) {
            if (travel.getId() == null) {
                continue;
            }
            boolean alreadyScheduled = outboxEventRepository
                    .existsByAggregateIdAndEventType(
                            travel.getId(),
                            OutboxEvent.EVENT_TYPE_UPSERTED);
            if (alreadyScheduled) {
                boolean indexScheduled = outboxEventRepository
                        .existsByAggregateIdAndEventType(
                                travel.getId(),
                                OutboxEvent.EVENT_TYPE_INDEX_UPSERTED);
                if (!indexScheduled) {
                    travelEventOutboxService.enqueueSearchIndexUpsert(travel);
                    created++;
                }
                continue;
            }
            travelEventOutboxService.enqueueUpsert(travel);
            created++;
        }
        return created;
    }
}
