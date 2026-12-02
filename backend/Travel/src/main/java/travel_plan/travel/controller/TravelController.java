package travel_plan.travel.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.response.PageResponse;
import travel_plan.travel.dto.response.TravelResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.service.TravelService;

import java.net.URI;
import java.security.Principal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("api/travels")
@AllArgsConstructor
public class TravelController {
    private final TravelService travelService;

    @GetMapping
    public ResponseEntity<PageResponse<TravelSummaryDto>> getTravels(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) TravelStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) TransportType transportType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(travelService.getTravels(q, status, startDate, endDate, transportType, page, size));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TravelResponse> create(@Valid @RequestBody CreateTravelRequest request,
            Principal principal) {
        TravelResponse created = travelService.create(request, principal.getName());
        URI location = URI.create("/api/travels/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

}
