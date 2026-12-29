package travel_plan.travel.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.dto.response.AvailabilityResponse;
import travel_plan.travel.dto.response.SubscriptionResponse;
import travel_plan.travel.dto.response.TravelerStatsResponse;
import travel_plan.travel.dto.response.TravelerProfileResponse;
import travel_plan.travel.service.SubscriptionService;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService service;

    @PostMapping("/travels/{travelId}/subscriptions")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVELER', 'TRAVEL_MANAGER')")
    @ResponseStatus(HttpStatus.CREATED)
    public SubscriptionResponse subscribe(@PathVariable UUID travelId, Authentication auth) {
        return service.subscribe(travelId, auth.getName(), isTravelManager(auth));
    }

    @GetMapping("/subscriptions/me")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVELER', 'TRAVEL_MANAGER')")
    public List<SubscriptionResponse> mine(Authentication auth) {
        return service.listMine(auth.getName());
    }

    @GetMapping("/subscriptions/me/stats")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVELER', 'TRAVEL_MANAGER')")
    public TravelerStatsResponse myStats(Authentication auth) {
        return service.statsMine(auth.getName());
    }

    @GetMapping("/subscriptions/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVELER', 'TRAVEL_MANAGER')")
    public SubscriptionResponse get(@PathVariable UUID id, Authentication auth) {
        return service.get(id, auth.getName(), isAdmin(auth));
    }

    @PostMapping("/subscriptions/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVELER', 'TRAVEL_MANAGER')")
    public SubscriptionResponse cancel(@PathVariable UUID id, Authentication auth) {
        return service.cancel(id, auth.getName(), isAdmin(auth));
    }

    @GetMapping("/travels/{travelId}/subscriptions")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TRAVEL_MANAGER')")
    public List<SubscriptionResponse> forTravel(@PathVariable UUID travelId, Authentication auth) {
        return service.listForTravel(travelId, auth.getName(), isAdmin(auth));
    }

    @GetMapping("/travels/{travelId}/subscribers/{travelerId}/profile")
    @PreAuthorize("hasAnyRole('ADMIN', 'TRAVEL_MANAGER')")
    public TravelerProfileResponse travelerProfile(
            @PathVariable UUID travelId, @PathVariable String travelerId, Authentication auth) {
        return service.travelerProfile(travelId, travelerId, auth.getName(), isAdmin(auth));
    }

    @GetMapping("/travels/{travelId}/availability")
    public AvailabilityResponse availability(@PathVariable UUID travelId) {
        return service.availability(travelId);
    }

    private boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    private boolean isTravelManager(Authentication auth) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TRAVEL_MANAGER"));
    }
}
