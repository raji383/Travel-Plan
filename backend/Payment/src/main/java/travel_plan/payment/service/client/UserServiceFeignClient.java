package travel_plan.payment.service.client;

import java.util.UUID;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import travel_plan.payment.config.TravelFeignConfiguration;
import travel_plan.payment.dto.feignclient.UserPaypalEmailResponse;

@FeignClient(name = "users", configuration = TravelFeignConfiguration.class)
public interface UserServiceFeignClient {

    @GetMapping("/internal/users/{id}/paypal-email")
    UserPaypalEmailResponse getPaypalEmail(@PathVariable("id") UUID userId);
}