package travel_plan.travel.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.response.ManagerStatsResponse;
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
}
