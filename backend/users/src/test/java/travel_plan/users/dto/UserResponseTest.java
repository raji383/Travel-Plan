package travel_plan.users.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.model.Role;
import travel_plan.users.model.User;

class UserResponseTest {

    @Test
    void fromMapsAllPublicUserFields() {
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setFirstName("Ada");
        user.setLastName("Lovelace");
        user.setEmail("ada@example.com");
        user.setPassword("must-not-be-exposed");
        user.setPhone("555-0100");
        user.setRole(Role.ADMIN);
        user.setEnabled(false);

        UserResponse response = UserResponse.from(user);

        assertThat(response.id()).isEqualTo(id);
        assertThat(response.username()).isEqualTo("Ada");
        assertThat(response.lastName()).isEqualTo("Lovelace");
        assertThat(response.email()).isEqualTo("ada@example.com");
        assertThat(response.phone()).isEqualTo("555-0100");
        assertThat(response.role()).isEqualTo("ADMIN");
        assertThat(response.enabled()).isFalse();
    }

    @Test
    void convenienceConstructorUsesSafeDefaults() {
        UserResponse response = new UserResponse("Ada", "ada@example.com", "TRAVELER");

        assertThat(response.id()).isNull();
        assertThat(response.username()).isEqualTo("Ada");
        assertThat(response.email()).isEqualTo("ada@example.com");
        assertThat(response.role()).isEqualTo("TRAVELER");
        assertThat(response.lastName()).isNull();
        assertThat(response.phone()).isNull();
        assertThat(response.enabled()).isTrue();
    }
}
