package travel_plan.payment.config;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import travel_plan.payment.service.PaymentService;
import travel_plan.payment.service.PayoutService;

@Component
@RequiredArgsConstructor
public class PaymentMaintenanceJob {

    private final PaymentService service;
    private final PayoutService payoutService;

    @Scheduled(fixedDelay = 3_600_000) // hourly
    void payouts() {
        payoutService.runPayouts();
    }

    @Scheduled(fixedDelay = 300_000) // every 5 minutes
    void reconcilePayouts() {
        payoutService.reconcilePayouts();
    }

    @Scheduled(fixedDelay = 30_000)
    void retryNotifications() {
        service.retryTravelNotifications();
    }

    @Scheduled(fixedDelay = 60_000)
    void reconcile() {
        service.reconcileProcessing();
    }

    @Scheduled(fixedDelay = 300_000)
    void refunds() {
        service.retryRefunds();
    }
}