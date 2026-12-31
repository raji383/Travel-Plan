package travel_plan.travel.controller;

import java.util.List;
import java.util.UUID;
import java.time.LocalDate;

import org.springframework.web.bind.annotation.PathVariable;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.search.TravelIndexDocument;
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

    @GetMapping("/index-documents")
    public ResponseEntity<List<TravelIndexDocument>> getIndexDocuments() {
        return ResponseEntity.ok(travelService.getAllIndexDocuments());
    }

    @GetMapping("/managers/{managerId}/travel-ids")
    public ResponseEntity<List<UUID>> getManagerTravelIds(@PathVariable String managerId) {
        return ResponseEntity.ok(travelService.getTravelIdsForInternal(managerId));
    }

    @PostMapping("/managers/{managerId}/cleanup")
    public ResponseEntity<Void> cleanupManagerTravels(@PathVariable UUID managerId) {
        travelService.cleanupManagerTravels(managerId, LocalDate.now());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/managers/{managerId}/eligible")
    public ResponseEntity<Boolean> managerEligibility(@PathVariable String managerId) {
        return ResponseEntity.ok(travelService.hasPublishedTravels(managerId));
    }
}
