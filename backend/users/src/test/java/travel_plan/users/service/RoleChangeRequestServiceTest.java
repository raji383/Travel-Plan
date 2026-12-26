package travel_plan.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import travel_plan.users.model.Role;
import travel_plan.users.model.RoleChangeRequest;
import travel_plan.users.model.User;
import travel_plan.users.repository.RoleChangeRequestRepository;
import travel_plan.users.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class RoleChangeRequestServiceTest {

    @Mock
    private RoleChangeRequestRepository requests;

    @Mock
    private UserRepository users;

    @Mock
    private AuthStateService authStateService;

    @InjectMocks
    private RoleChangeRequestService service;

    @Test
    void approvingPendingRequestPromotesTravelerAndMarksRequestReviewed() {
        UUID userId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setFirstName("Ada");
        user.setEmail("ada@example.com");
        user.setRole(Role.TRAVELER);

        RoleChangeRequest request = new RoleChangeRequest();
        request.setId(requestId);
        request.setTravelerId(userId);

        when(requests.findById(requestId)).thenReturn(Optional.of(request));
        when(requests.save(any(RoleChangeRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(users.save(user)).thenReturn(user);

        var response = service.review(requestId, true);

        assertThat(response.status()).isEqualTo(RoleChangeRequest.Status.APPROVED);
        assertThat(response.reviewedAt()).isNotNull();
        assertThat(user.getRole()).isEqualTo(Role.TRAVEL_MANAGER);
        verify(users).save(user);
    }
}
