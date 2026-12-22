package travel_plan.payment.config;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import travel_plan.payment.service.PaymentService;

@Component
@RequiredArgsConstructor
public class PaymentMaintenanceJob {

    private final PaymentService service;

    @Scheduled(fixedDelay = 30_000)
    void retryNotifications() { service.retryTravelNotifications(); }

    @Scheduled(fixedDelay = 60_000)
    void reconcile() { service.reconcileProcessing(); }

    @Scheduled(fixedDelay = 300_000)
    void refunds() { service.retryRefunds(); }
}