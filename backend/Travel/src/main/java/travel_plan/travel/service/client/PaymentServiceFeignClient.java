package travel_plan.travel.service.client;

import java.util.UUID;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import travel_plan.travel.dto.events.ReleaseSubscriptionRequest;
import travel_plan.travel.dto.events.ReleaseSubscriptionResponse;

@FeignClient(name = "payment", configuration = PaymentFeignConfiguration.class)
public interface PaymentServiceFeignClient {

    @PostMapping("/internal/payments/subscriptions/{subscriptionId}/release")
    ReleaseSubscriptionResponse release(
            @PathVariable("subscriptionId") UUID subscriptionId,
            @RequestBody ReleaseSubscriptionRequest request);
}