package travel_plan.travel.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "travel.recommendation-outbox.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class TravelOutboxPublisherScheduler {

    private final TravelOutboxPublisher travelOutboxPublisher;

    @Scheduled(
            fixedDelayString = "${travel.recommendation-outbox.poll-interval-ms:1000}",
            initialDelayString = "${travel.recommendation-outbox.initial-delay-ms:1000}")
    public void publishPendingEvents() {
        travelOutboxPublisher.publishPending();
    }
}
