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
import travel_plan.travel.dto.request.CreateActivityRequest;
import travel_plan.travel.dto.request.UpdateActivityRequest;
import travel_plan.travel.dto.response.ActivityResponse;
import travel_plan.travel.service.ActivityService;

@RestController
@RequestMapping("api/travels")
@RequiredArgsConstructor

public class ActivityController {
    private final ActivityService activityService;

    @PostMapping("{destinationId}/activities")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<ActivityResponse> create(@PathVariable UUID destinationId,
            @Valid @RequestBody CreateActivityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(activityService.addActivity(destinationId, request));
    }

    @PutMapping("{id}/activities")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<ActivityResponse> update(@PathVariable UUID id,
            @Valid @RequestBody UpdateActivityRequest request) {
        return ResponseEntity.ok(activityService.updateActivity(id, request));
    }

    @DeleteMapping("{id}/activities")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        activityService.deleteActivity(id);
        return ResponseEntity.noContent().build();
    }
}
