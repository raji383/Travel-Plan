package travel_plan.users.controller.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import travel_plan.users.dto.response.PaypalEmailResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.service.UsersService;

@RestController
@RequestMapping("/internal/users")
@RequiredArgsConstructor
public class InternalUserController {

    private final UsersService usersService;

    @Value("${app.internal-token:}")
    private String internalToken;

    @GetMapping("/{id}/paypal-email")
    public PaypalEmailResponse getPaypalEmail(
            @PathVariable UUID id,
            @RequestHeader(name = "X-Internal-Token", required = false) String token) {
        if (token == null || internalToken.isBlank()
                || !MessageDigest.isEqual(
                        internalToken.getBytes(StandardCharsets.UTF_8),
                        token.getBytes(StandardCharsets.UTF_8))) {
            throw ApiException.unauthorized("Invalid internal token");
        }
        return usersService.getPaypalEmail(id);
    }
}