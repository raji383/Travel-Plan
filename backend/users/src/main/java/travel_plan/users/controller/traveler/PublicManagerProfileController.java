package travel_plan.users.controller.traveler;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import travel_plan.users.dto.response.PublicManagerProfileResponse;
import travel_plan.users.service.PublicManagerProfileService;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class PublicManagerProfileController {
    private final PublicManagerProfileService service;

    @GetMapping("/{id}/public-profile")
    public PublicManagerProfileResponse getProfile(@PathVariable UUID id) {
        return service.getProfile(id);
    }
}
