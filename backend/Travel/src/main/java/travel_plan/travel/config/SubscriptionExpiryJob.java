package travel_plan.travel.config;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import travel_plan.travel.service.SubscriptionService;

@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionExpiryJob {

    private final SubscriptionService service;

    @Scheduled(fixedDelay = 60_000)
    public void run() {
        int n = service.expirePending();
        if (n > 0) log.info("Expired {} unpaid subscriptions", n);
    }
}