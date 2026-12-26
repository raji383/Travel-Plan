package travel_plan.recommendation.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import lombok.RequiredArgsConstructor;
import travel_plan.recommendation.service.TravelGraphService;

/**
 * Reconciles subscriptions for archived travels whose end date has passed.
 * Travel snapshot events perform the same conversion when an archived snapshot
 * arrives; this scheduler covers the case where the end date passes after the
 * snapshot was consumed.
 */
@Configuration
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "recommendation.reconciliation.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class GraphReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(GraphReconciliationScheduler.class);

    private final TravelGraphService travelGraphService;

    @Scheduled(
            fixedDelayString = "${recommendation.reconciliation.interval-ms:300000}",
            initialDelayString = "${recommendation.reconciliation.initial-delay-ms:60000}")
    public void reconcileCompletedSubscriptions() {
        log.debug("Running completed-subscription reconciliation");
        travelGraphService.reconcileCompletedSubscriptions();
    }
}
