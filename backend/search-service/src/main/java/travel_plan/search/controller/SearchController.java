package travel_plan.search.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import travel_plan.search.dto.response.PageResponse;
import travel_plan.search.dto.response.TravelSuggestionDto;
import travel_plan.search.dto.response.TravelSummaryDto;
import travel_plan.search.model.enums.TravelStatus;
import travel_plan.search.model.enums.TransportType;
import travel_plan.search.service.ElasticsearchService;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    private final ElasticsearchService elasticsearchService;

    public SearchController(ElasticsearchService elasticsearchService) {
        this.elasticsearchService = elasticsearchService;
    }

    @GetMapping("/travels")
    public ResponseEntity<PageResponse<TravelSummaryDto>> searchTravels(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) TravelStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) TransportType transportType,
            @RequestParam(required = false) java.math.BigDecimal minPrice,
            @RequestParam(required = false) java.math.BigDecimal maxPrice,
            @RequestParam(required = false) List<UUID> travelIds,
            @RequestParam(defaultValue = "date") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageResponse<TravelSummaryDto> result = elasticsearchService.search(
                q, status, startDate, endDate, transportType, minPrice, maxPrice, travelIds, sort, page, size);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/suggestions")
    public ResponseEntity<List<TravelSuggestionDto>> getSuggestions(
            @RequestParam(required = false) String q) {
        List<TravelSuggestionDto> result = elasticsearchService.suggest(q);
        return ResponseEntity.ok(result);
    }
}
