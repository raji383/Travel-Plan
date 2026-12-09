package travel_plan.travel.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import travel_plan.travel.dto.request.ChangeTravelStatusRequest;
import travel_plan.travel.dto.request.CreateTravelRequest;
import travel_plan.travel.dto.request.UpdateDiscountRequest;
import travel_plan.travel.dto.request.UpdateTravelRequest;
import travel_plan.travel.dto.response.DiscountResponse;
import travel_plan.travel.dto.response.PageResponse;
import travel_plan.travel.dto.response.PopularDestinationResponse;
import travel_plan.travel.dto.response.TravelDetailResponse;
import travel_plan.travel.dto.response.TravelResponse;
import travel_plan.travel.dto.response.TravelSummaryDto;
import travel_plan.travel.model.enums.TransportType;
import travel_plan.travel.model.enums.TravelStatus;
import travel_plan.travel.service.TravelService;

import java.net.URI;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;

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

    @GetMapping("/destinations/popular")
    public ResponseEntity<List<PopularDestinationResponse>> getPopularDestinations() {
        return ResponseEntity.ok(travelService.getPopularDestinations());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TravelDetailResponse> getTravelById(@PathVariable UUID id) {
        return ResponseEntity.ok(travelService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TravelResponse> create(@Valid @RequestBody CreateTravelRequest request,
            Principal principal) {
        TravelResponse created = travelService.create(request, principal.getName());
        URI location = URI.create("/api/travels/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TravelResponse> putMethodName(@RequestBody @Valid UpdateTravelRequest request,
            Principal principal, @PathVariable String id) {

        return ResponseEntity.ok(travelService.update(id, request, principal.getName()));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> postMethodName(Principal principal, @PathVariable String id) {
        return ResponseEntity.ok().body(travelService.cancelTravel(id, principal.getName()));
    }

    @PatchMapping("/{id}/discount")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DiscountResponse> discountTravel(Principal principal, @PathVariable String id,
            @RequestBody @Valid UpdateDiscountRequest request) {
        return ResponseEntity.ok().body(travelService.discountTravel(id, principal.getName(), request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> changeStatus(Principal principal, @PathVariable UUID id,
            @RequestBody @Valid ChangeTravelStatusRequest request) {
        travelService.changeStatus(id, principal.getName(), request.status());
        return ResponseEntity.ok().body("Travel status changed successfully");
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> deleteTravel(Principal principal, @PathVariable UUID id) {
        travelService.deleteTravel(id, principal.getName());
        return ResponseEntity.ok().body("Travel deleted successfully");
    }
}
