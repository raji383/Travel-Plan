package travel_plan.travel.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "travel.recommendation-outbox.backfill-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class TravelOutboxBackfillRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TravelOutboxBackfillRunner.class);

    private final TravelOutboxBackfillService travelOutboxBackfillService;

    @Override
    public void run(ApplicationArguments args) {
        int created = travelOutboxBackfillService.backfillExistingTravels();
        if (created > 0) {
            log.info("Queued {} existing travels for recommendation graph synchronization", created);
        }
    }
}
