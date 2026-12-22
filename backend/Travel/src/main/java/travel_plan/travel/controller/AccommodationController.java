package travel_plan.travel.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.request.CreateAccommodationRequest;
import travel_plan.travel.dto.request.UpdateAccommodationRequest;
import travel_plan.travel.dto.response.AccommodationResponse;
import travel_plan.travel.service.AccommodationService;

@RestController
@RequestMapping("api/travels")
@RequiredArgsConstructor
public class AccommodationController {
    private final AccommodationService accommodationService;

    @PostMapping("{destinationId}/accommodations")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    
    public ResponseEntity<AccommodationResponse> create(@PathVariable UUID destinationId,
            @Valid @RequestBody CreateAccommodationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accommodationService.addAccommodation(destinationId, request));
    }

    @PutMapping("{id}/accommodations")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    
    public ResponseEntity<AccommodationResponse> update(@PathVariable UUID id,
            @Valid @RequestBody UpdateAccommodationRequest request) {
        return ResponseEntity.ok(accommodationService.updateAccommodation(id, request));
    }

    @DeleteMapping("{id}/accommodations")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        accommodationService.deleteAccommodation(id);
        return ResponseEntity.noContent().build();
    }
}
