package travel_plan.travel.helpers;

import java.time.Clock;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.events.SubscriptionCancelledEvent;
import travel_plan.travel.service.SubscriptionPaymentReleaseOutboxService;

@Component
@RequiredArgsConstructor
public class SubscriptionPaymentReleaseOutboxListener {

    private final SubscriptionPaymentReleaseOutboxService outbox;
    private final Clock clock;

    @EventListener
    public void enqueuePaymentRelease(SubscriptionCancelledEvent event) {
        String reason = event.refundNeeded() ? "SUBSCRIPTION_CANCELLED" : "UNPAID_CANCELLED";
        outbox.enqueue(event.subscriptionId(), reason, clock.instant());
    }
}
