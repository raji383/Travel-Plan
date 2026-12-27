package travel_plan.users.controller.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class InternalAuthStateControllerTest {
    @Mock
    private UserRepository userRepository;

    @Test
    void rejectsMissingOrInvalidInternalToken() {
        var controller = new InternalAuthStateController(userRepository, "secret");

        assertThat(controller.getUserState(UUID.randomUUID(), null).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(controller.getUserState(UUID.randomUUID(), "wrong").getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(userRepository);
    }

    @Test
    void returnsCurrentAuthStateForAuthorizedRequest() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setRole(Role.TRAVEL_MANAGER);
        user.setTokenVersion(7);
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        var controller = new InternalAuthStateController(userRepository, "secret");

        var response = controller.getUserState(id, "secret");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(
                new InternalAuthStateController.AuthUserState(id, "TRAVEL_MANAGER", 7, "ACTIVE"));
    }

    @Test
    void returnsNotFoundWhenAuthorizedUserDoesNotExist() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.empty());
        var controller = new InternalAuthStateController(userRepository, "secret");

        assertThat(controller.getUserState(id, "secret").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
