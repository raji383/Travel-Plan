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
import travel_plan.travel.dto.request.CreateTransportationRequest;
import travel_plan.travel.dto.request.UpdateTransportationRequest;
import travel_plan.travel.dto.response.TransportationResponse;
import travel_plan.travel.service.TransportationService;

@RestController
@RequestMapping("api/travels")
@RequiredArgsConstructor
public class TransportationController {
    private final TransportationService transportationService;

    @PostMapping("{travelId}/transportations")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<TransportationResponse> create(@PathVariable UUID travelId,
            @Valid @RequestBody CreateTransportationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transportationService.addTransportation(travelId, request));
    }

    @PutMapping("{id}/transportations")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<TransportationResponse> update(@PathVariable UUID id,
            @Valid @RequestBody UpdateTransportationRequest request) {
        return ResponseEntity.ok(transportationService.updateTransportation(id, request));
    }

    @DeleteMapping("{id}/transportations")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        transportationService.deleteTransportation(id);
        return ResponseEntity.noContent().build();
    }
}
