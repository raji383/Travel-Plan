package travel_plan.payment.helpers;

import java.util.UUID;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import travel_plan.payment.config.TravelFeignConfiguration;
import travel_plan.payment.dto.feignclient.PaymentConfirmationRequest;
import travel_plan.payment.dto.feignclient.SubscriptionPaymentInfo;
import travel_plan.payment.dto.feignclient.TravelConfirmation;

@FeignClient(name = "travel", configuration = TravelFeignConfiguration.class)
public interface TravelServiceFeignClient {

    @GetMapping("/internal/subscriptions/{id}/payment-info")
    SubscriptionPaymentInfo getPaymentInfo(@PathVariable("id") UUID subscriptionId);

    @PostMapping("/internal/subscriptions/{id}/confirm")
    TravelConfirmation confirm(@PathVariable("id") UUID subscriptionId,
                               @RequestBody PaymentConfirmationRequest request);
}
