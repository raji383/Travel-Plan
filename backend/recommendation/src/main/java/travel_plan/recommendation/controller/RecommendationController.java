package travel_plan.recommendation.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import travel_plan.recommendation.dto.response.RecommendationResponse;
import travel_plan.recommendation.dto.response.PopularDestinationResponse;
import travel_plan.recommendation.dto.response.TravelHistoryResponse;
import travel_plan.recommendation.service.RecommendationService;
import travel_plan.recommendation.service.TravelGraphService;

@RestController
@RequestMapping("/api/recommendations")
@Validated
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final TravelGraphService travelGraphService;

    @GetMapping
    public ResponseEntity<List<RecommendationResponse>> getRecommendations(
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit,
            Authentication authentication) {
        return ResponseEntity.ok(recommendationService.getRecommendations(limit));
    }

    @GetMapping("/destinations/popular")
    public ResponseEntity<List<PopularDestinationResponse>> getPopularDestinations() {
        return ResponseEntity.ok(travelGraphService.getPopularDestinations());
    }

    @GetMapping("/history")
    public ResponseEntity<List<TravelHistoryResponse>> getHistory(
            Authentication authentication) {
        return ResponseEntity.ok(recommendationService.getHistory());
    }
}
