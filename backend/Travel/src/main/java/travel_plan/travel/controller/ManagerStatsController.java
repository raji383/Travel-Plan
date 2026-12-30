package travel_plan.travel.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import java.util.List;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.response.ManagerStatsResponse;
import travel_plan.travel.dto.response.TravelResponse;
import travel_plan.travel.service.TravelService;

@RestController
@RequestMapping("/api/managers")
@RequiredArgsConstructor
public class ManagerStatsController {
    private final TravelService travelService;

    @GetMapping("/{managerId}/stats")
    public ResponseEntity<ManagerStatsResponse> getManagerStats(@PathVariable String managerId) {
        return ResponseEntity.ok(travelService.getManagerStats(managerId));
    }

    @GetMapping("/me/travels")
    @PreAuthorize("hasAnyRole('TRAVEL_MANAGER', 'ADMIN')")
    public ResponseEntity<List<TravelResponse>> getMyTravels(Authentication authentication) {
        return ResponseEntity.ok(travelService.getManagerTravels(authentication.getName()));
    }
}
