package travel_plan.travel.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.service.TravelService;

@RestController
@RequestMapping("/internal/travels")
@RequiredArgsConstructor
public class InternalTravelSummaryController {
    private final TravelService travelService;

    @GetMapping("/summaries")
    public ResponseEntity<List<TravelSummaryDto>> getTravelSummaries(@RequestParam List<UUID> ids) {
        return ResponseEntity.ok(travelService.getTravelSummariesByIds(ids));
    }
}
