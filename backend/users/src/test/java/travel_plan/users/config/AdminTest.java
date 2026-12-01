package travel_plan.users.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;

import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void seedDefaultAdmin_createsAdminWhenMissing() throws Exception {
        when(userRepository.existsByEmail("admin@travel-plan.com")).thenReturn(false);
        when(passwordEncoder.encode("StrongPassword123!")).thenReturn("hashed-admin");

        CommandLineRunner runner = new Admin().seedDefaultAdmin(
                userRepository, passwordEncoder, "admin@travel-plan.com", "StrongPassword123!");
        runner.run();

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("admin@travel-plan.com");
        assertThat(saved.getValue().getPassword()).isEqualTo("hashed-admin");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void seedDefaultAdmin_doesNothingWhenAdminAlreadyExists() throws Exception {
        when(userRepository.existsByEmail("admin@travel-plan.com")).thenReturn(true);

        CommandLineRunner runner = new Admin().seedDefaultAdmin(
                userRepository, passwordEncoder, "admin@travel-plan.com", "StrongPassword123!");
        runner.run();

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }
}
