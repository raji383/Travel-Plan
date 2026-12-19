package travel_plan.travel.search.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.search.service.TravelIndexingService;

@Component
@RequiredArgsConstructor
@Slf4j
public class TravelIndexingListener {

    private final TravelIndexingService travelIndexingService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleTravelIndexing(TravelIndexingEvent event) {
        try {
            travelIndexingService.index(event.travelId());
        } catch (Exception exception) {
            log.error("Failed to index travel with id: {}", event.travelId(), exception);
        }
    }
}