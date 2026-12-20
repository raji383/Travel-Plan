package travel_plan.users.controller.traveler;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import travel_plan.users.dto.response.RoleChangeRequestResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.service.RoleChangeRequestService;

@RestController
@RequestMapping("/api/traveler/role-request")
public class TravelerController {
    private final RoleChangeRequestService service;

    public TravelerController(RoleChangeRequestService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RoleChangeRequestResponse requestRoleChange(
            @RequestHeader("X-Authenticated-User-Id") UUID userId,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role) {
        if (!"TRAVELER".equals(role)) throw ApiException.forbidden("Traveler access required");
        return service.submit(userId);
    }

    @GetMapping
    public RoleChangeRequestResponse getMyRequest(
            @RequestHeader("X-Authenticated-User-Id") UUID userId,
            @RequestHeader(value = "X-Authenticated-Role", required = false) String role) {
        if (!"TRAVELER".equals(role)) throw ApiException.forbidden("Traveler access required");
        return service.getMine(userId);
    }
}
