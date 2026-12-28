package travel_plan.travel.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import travel_plan.travel.dto.response.SubscriptionResponse;
import travel_plan.travel.dto.response.TravelerStatsResponse;
import travel_plan.travel.dto.response.TravelerProfileResponse;
import travel_plan.travel.model.enums.SubscriptionStatus;
import travel_plan.travel.service.SubscriptionService;

@ExtendWith(MockitoExtension.class)
class SubscriptionControllerTest {

    @Mock
    private SubscriptionService service;

    @InjectMocks
    private SubscriptionController controller;

    @Test
    void travelerEndpointsDelegateWithAuthenticatedUserId() {
        UUID travelId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        var auth = new UsernamePasswordAuthenticationToken(
                "traveler-1", null, List.of(new SimpleGrantedAuthority("ROLE_TRAVELER")));
        var response = response(subscriptionId, travelId);
        when(service.subscribe(travelId, "traveler-1", false)).thenReturn(response);
        when(service.listMine("traveler-1")).thenReturn(List.of(response));
        when(service.statsMine("traveler-1")).thenReturn(new TravelerStatsResponse(2, 1));
        when(service.get(subscriptionId, "traveler-1", false)).thenReturn(response);
        when(service.cancel(subscriptionId, "traveler-1", false)).thenReturn(response);

        assertThat(controller.subscribe(travelId, auth)).isSameAs(response);
        assertThat(controller.mine(auth)).containsExactly(response);
        assertThat(controller.myStats(auth)).isEqualTo(new TravelerStatsResponse(2, 1));
        assertThat(controller.get(subscriptionId, auth)).isSameAs(response);
        assertThat(controller.cancel(subscriptionId, auth)).isSameAs(response);

        verify(service).subscribe(travelId, "traveler-1", false);
        verify(service).listMine("traveler-1");
        verify(service).statsMine("traveler-1");
        verify(service).get(subscriptionId, "traveler-1", false);
        verify(service).cancel(subscriptionId, "traveler-1", false);
    }

    @Test
    void adminEndpointsPassAdminPrivilegeToService() {
        UUID travelId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();
        var auth = new UsernamePasswordAuthenticationToken(
                "admin-1", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        var response = response(subscriptionId, travelId);
        when(service.subscribe(travelId, "admin-1", false)).thenReturn(response);
        when(service.listMine("admin-1")).thenReturn(List.of(response));
        when(service.get(subscriptionId, "admin-1", true)).thenReturn(response);
        when(service.cancel(subscriptionId, "admin-1", true)).thenReturn(response);

        assertThat(controller.subscribe(travelId, auth)).isSameAs(response);
        assertThat(controller.mine(auth)).containsExactly(response);
        assertThat(controller.get(subscriptionId, auth)).isSameAs(response);
        assertThat(controller.cancel(subscriptionId, auth)).isSameAs(response);

        verify(service).subscribe(travelId, "admin-1", false);
        verify(service).listMine("admin-1");
        verify(service).get(subscriptionId, "admin-1", true);
        verify(service).cancel(subscriptionId, "admin-1", true);
    }

    @Test
    void managerSubscriptionPassesTheOwnTravelGuardFlag() {
        UUID travelId = UUID.randomUUID();
        var auth = new UsernamePasswordAuthenticationToken(
                "manager-1", null, List.of(new SimpleGrantedAuthority("ROLE_TRAVEL_MANAGER")));
        var response = response(UUID.randomUUID(), travelId);
        when(service.subscribe(travelId, "manager-1", true)).thenReturn(response);

        assertThat(controller.subscribe(travelId, auth)).isSameAs(response);

        verify(service).subscribe(travelId, "manager-1", true);
    }

    @Test
    void managerTravelerProfileDelegatesWithManagerIdentityAndNonAdminScope() {
        UUID travelId = UUID.randomUUID();
        var auth = new UsernamePasswordAuthenticationToken(
                "manager-1", null, List.of(new SimpleGrantedAuthority("ROLE_TRAVEL_MANAGER")));
        var response = new TravelerProfileResponse("Taylor", "Reed", List.of());
        when(service.travelerProfile(travelId, "traveler-1", "manager-1", false)).thenReturn(response);

        assertThat(controller.travelerProfile(travelId, "traveler-1", auth)).isSameAs(response);

        verify(service).travelerProfile(travelId, "traveler-1", "manager-1", false);
    }

    private SubscriptionResponse response(UUID subscriptionId, UUID travelId) {
        return new SubscriptionResponse(
                subscriptionId, travelId, "Atlas Tour", "traveler-1",
                SubscriptionStatus.PENDING_PAYMENT, BigDecimal.valueOf(100), "MAD",
                Instant.parse("2026-01-10T12:15:00Z"),
                Instant.parse("2026-01-10T12:00:00Z"), null, null);
    }
}
