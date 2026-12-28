package travel_plan.travel.service.client;

import java.util.UUID;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "users", configuration = PaymentFeignConfiguration.class)
public interface UserServiceFeignClient {

    @GetMapping("/internal/users/{id}/paypal-email")
    UserPaypalEmailResponse getPaypalEmail(@PathVariable("id") UUID userId);

    @GetMapping("/internal/users/{id}/summary")
    UserSummaryResponse getUserSummary(@PathVariable("id") UUID userId);
}
