package travel_plan.users.controller.manager;

import java.util.UUID;

import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import travel_plan.users.dto.request.PaypalEmailRequest;
import travel_plan.users.dto.response.PaypalEmailResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.service.UsersService;

@RestController
@RequestMapping("/api/users/me/paypal-email")
@RequiredArgsConstructor
public class ManagerPayoutProfileController {

    private final UsersService usersService;

    @GetMapping
    public PaypalEmailResponse get(
            @RequestHeader("X-Authenticated-User-Id") UUID userId,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role) {
        requireManagerOrAdmin(role);
        return usersService.getPaypalEmail(userId);
    }

    @PutMapping
    public PaypalEmailResponse update(
            @RequestHeader("X-Authenticated-User-Id") UUID userId,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role,
            @Valid @RequestBody PaypalEmailRequest request) {
        requireManagerOrAdmin(role);
        return usersService.updatePaypalEmail(userId, request.paypalEmail());
    }

    private static void requireManagerOrAdmin(String role) {
        if (!"TRAVEL_MANAGER".equals(role) && !"ADMIN".equals(role)) {
            throw ApiException.forbidden("Travel manager access required");
        }
    }
}