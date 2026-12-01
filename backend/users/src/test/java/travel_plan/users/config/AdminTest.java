package travel_plan.users.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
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
        PasswordEncoder bcrypt = new BCryptPasswordEncoder();

        CommandLineRunner runner = new Admin().seedDefaultAdmin(
                userRepository, bcrypt, "admin@travel-plan.com", "StrongPassword123!");
        runner.run();

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("admin@travel-plan.com");
        assertThat(bcrypt.matches("StrongPassword123!", saved.getValue().getPassword())).isTrue();
        assertThat(saved.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(saved.getValue().isEnabled()).isTrue();
    }

    @Test
    void seedDefaultAdmin_skipsWhenBothCredentialsAreAbsent() throws Exception {
        CommandLineRunner runner = new Admin().seedDefaultAdmin(
                userRepository, passwordEncoder, "", "");

        runner.run();

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void seedDefaultAdmin_treatsNullCredentialsAsAbsent() throws Exception {
        CommandLineRunner runner = new Admin().seedDefaultAdmin(
                userRepository, passwordEncoder, null, null);

        runner.run();

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void seedDefaultAdmin_failsWhenOnlyOneCredentialIsProvided() {
        CommandLineRunner runner = new Admin().seedDefaultAdmin(
                userRepository, passwordEncoder, "admin@travel-plan.com", "");

        assertThatThrownBy(() -> runner.run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Both ADMIN_EMAIL and ADMIN_PASSWORD must be configured.");

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void seedDefaultAdmin_failsWhenEmailIsMissingButPasswordIsProvided() {
        CommandLineRunner runner = new Admin().seedDefaultAdmin(
                userRepository, passwordEncoder, "", "StrongPassword123!");

        assertThatThrownBy(() -> runner.run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Both ADMIN_EMAIL and ADMIN_PASSWORD must be configured.");

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void seedDefaultAdmin_rejectsAnAdminPasswordThatIsTooShort() {
        CommandLineRunner runner = new Admin().seedDefaultAdmin(
                userRepository, passwordEncoder, "admin@travel-plan.com", "too-short");

        assertThatThrownBy(() -> runner.run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("ADMIN_PASSWORD must be at least 12 characters and at most 72 UTF-8 bytes.");

        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void seedDefaultAdmin_rejectsAdminPasswordOverTheUtf8ByteLimit() {
        String passwordWithTooManyUtf8Bytes = "\uD83D\uDE00".repeat(19);
        CommandLineRunner runner = new Admin().seedDefaultAdmin(
                userRepository, passwordEncoder, "admin@travel-plan.com", passwordWithTooManyUtf8Bytes);

        assertThatThrownBy(() -> runner.run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("ADMIN_PASSWORD must be at least 12 characters and at most 72 UTF-8 bytes.");

        verifyNoInteractions(userRepository, passwordEncoder);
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
