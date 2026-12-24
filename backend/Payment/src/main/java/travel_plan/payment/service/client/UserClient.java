package travel_plan.payment.service.client;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserClient {

    private final UserServiceFeignClient client;

    public Optional<String> getPaypalEmail(String managerId) {
        UUID userId;
        try {
            userId = UUID.fromString(managerId);
        } catch (IllegalArgumentException e) {
            log.warn("Skipping payout: managerId '{}' is not a valid UUID", managerId);
            return Optional.empty();
        }
        try {
            var res = client.getPaypalEmail(userId);
            if (res == null || res.paypalEmail() == null || res.paypalEmail().isBlank()) {
                return Optional.empty();
            }
            return Optional.of(res.paypalEmail().trim());
        } catch (FeignException.NotFound e) {
            log.warn("Skipping payout: manager {} not found in users service", userId);
            return Optional.empty();
        }
    }
}