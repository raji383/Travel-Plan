package travel_plan.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import travel_plan.users.client.TravelManagerEligibilityClient;
import travel_plan.users.exception.ApiException;
import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PublicManagerProfileServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private TravelManagerEligibilityClient travelClient;

    @Test
    void returnsOnlyThePublicFieldsForEnabledTravelManager() {
        UUID id = UUID.randomUUID();
        User user = user(id, Role.TRAVEL_MANAGER, true);
        when(userRepository.findById(id)).thenReturn(Optional.of(user));

        var profile = new PublicManagerProfileService(userRepository, travelClient).getProfile(id);

        assertThat(profile).usingRecursiveComparison().isEqualTo(
                new travel_plan.users.dto.response.PublicManagerProfileResponse(id, "Morgan", "Lee"));
        verify(travelClient, never()).hasPublishedTravels(id);
    }

    @Test
    void adminIsManagerOnlyWhenTheyOwnPublishedTravels() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.of(user(id, Role.ADMIN, true)));
        when(travelClient.hasPublishedTravels(id)).thenReturn(true);

        assertThat(new PublicManagerProfileService(userRepository, travelClient).getProfile(id).id()).isEqualTo(id);
    }

    @Test
    void returnsNotFoundForNonManagersAndDisabledOrDeletedAccounts() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.of(user(id, Role.TRAVELER, true)));
        var service = new PublicManagerProfileService(userRepository, travelClient);
        assertThatThrownBy(() -> service.getProfile(id)).isInstanceOf(ApiException.class);

        when(userRepository.findById(id)).thenReturn(Optional.of(user(id, Role.TRAVEL_MANAGER, false)));
        assertThatThrownBy(() -> service.getProfile(id)).isInstanceOf(ApiException.class);

        when(userRepository.findById(id)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getProfile(id)).isInstanceOf(ApiException.class);
    }

    private static User user(UUID id, Role role, boolean enabled) {
        User user = new User();
        user.setId(id);
        user.setFirstName("Morgan");
        user.setLastName("Lee");
        user.setEmail("private@example.com");
        user.setPhone("555-0100");
        user.setPaypalEmail("pay@example.com");
        user.setRole(role);
        user.setEnabled(enabled);
        return user;
    }
}
