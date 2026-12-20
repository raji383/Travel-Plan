package travel_plan.travel.search.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.search.service.TravelIndexOutboxService;

@Component
@RequiredArgsConstructor
public class TravelIndexingListener {

    private final TravelIndexOutboxService travelIndexOutboxService;

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void handleTravelIndexing(TravelIndexingEvent event) {
        travelIndexOutboxService.enqueueIndex(event.travelId());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void handleTravelDeleted(TravelDeletedEvent event) {
        travelIndexOutboxService.enqueueDelete(event.travelId());
    }
}
