package travel_plan.travel.config;

import java.time.Clock;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.dto.events.ReleaseSubscriptionRequest;
import travel_plan.travel.service.SubscriptionPaymentReleaseOutboxService;
import travel_plan.travel.service.client.PaymentServiceFeignClient;

@Component
@ConditionalOnProperty(prefix = "travel.payment-release-outbox", name = "enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class SubscriptionPaymentReleaseOutboxJob {

    private final SubscriptionPaymentReleaseOutboxService outbox;
    private final PaymentServiceFeignClient paymentClient;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${travel.payment-release-outbox.poll-delay:5000}")
    public void processDueReleases() {
        for (var release : outbox.claimDue(clock.instant())) {
            try {
                paymentClient.release(release.subscriptionId(), new ReleaseSubscriptionRequest(release.reason()));
                outbox.complete(release.id());
            } catch (RuntimeException error) {
                outbox.retry(release.id(), release.attempts(), clock.instant());
                log.error("Payment release for subscription {} failed; retry scheduled", release.subscriptionId(), error);
            }
        }
    }
}
