package travel_plan.travel.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.request.CreateDestinationRequest;
import travel_plan.travel.dto.request.UpdateDestinationRequest;
import travel_plan.travel.dto.response.DestinationResponse;
import travel_plan.travel.service.DestinationService;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("api/travels")
@RequiredArgsConstructor
public class DestinationController {
    private final DestinationService destinationService;

    @PostMapping("{travelId}/destinations")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<DestinationResponse> postMethodName(@RequestBody @Valid CreateDestinationRequest request,
            @PathVariable UUID travelId) {
        DestinationResponse response = destinationService.addDestination(travelId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("{id}/destinations")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<DestinationResponse> update(@PathVariable UUID id,
            @Valid @RequestBody UpdateDestinationRequest request) {
        return ResponseEntity.ok(destinationService.updateDestination(id, request));
    }

    @DeleteMapping("{id}/destinations")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        destinationService.deleteDestination(id);
        return ResponseEntity.noContent().build(); 
    }

}
