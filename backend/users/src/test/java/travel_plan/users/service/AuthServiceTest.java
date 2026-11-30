package travel_plan.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import travel_plan.users.dto.request.LoginRequest;
import travel_plan.users.dto.request.RegisterRequest;
import travel_plan.users.dto.response.LoginResponse;
import travel_plan.users.dto.response.RegistrationResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;
import travel_plan.users.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String PASSWORD = "Passw0rd!";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    // ---------- helpers ----------

    private static RegisterRequest registerRequest(String username, String email, String password, String confirm) {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(username);
        request.setEmail(email);
        request.setPassword(password);
        request.setConfirmPassword(confirm);
        return request;
    }

    private static LoginRequest loginRequest(String username, String password) {
        LoginRequest request = new LoginRequest();
        request.setUsername(username);
        request.setPassword(password);
        return request;
    }

    private static User storedUser() {
        User user = new User();
        user.setId("user-1");
        user.setUsername("reda");
        user.setEmail("reda@test.com");
        user.setPassword("hashed");
        user.setRole("USER");
        return user;
    }

    private static void assertApiError(Throwable error, HttpStatus status, String message) {
        assertThat(error).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus()).isEqualTo(status);
            assertThat(ex.getMessage()).isEqualTo(message);
        });
    }

    // ---------- register ----------

    @Test
    void register_savesNormalizedUserWithHashedPasswordAndUserRole() {
        when(userRepository.existsByUsername("reda")).thenReturn(false);
        when(userRepository.existsByEmail("reda@test.com")).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hashed");

        RegistrationResponse response = authService.register(
                registerRequest("  reda ", "  Reda@Test.COM ", PASSWORD, PASSWORD));

        assertThat(response.username()).isEqualTo("reda");
        assertThat(response.email()).isEqualTo("reda@test.com");
        assertThat(response.role()).isEqualTo("USER");

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("reda");
        assertThat(saved.getValue().getEmail()).isEqualTo("reda@test.com");
        assertThat(saved.getValue().getPassword()).isEqualTo("hashed");
        assertThat(saved.getValue().getRole()).isEqualTo("USER");
    }

    @Test
    void register_rejectsWhenPasswordsDoNotMatch() {
        RegisterRequest request = registerRequest("reda", "reda@test.com", PASSWORD, "Different1!");

        assertThatThrownBy(() -> authService.register(request))
                .satisfies(error -> assertApiError(error, HttpStatus.BAD_REQUEST, "Passwords do not match"));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void register_rejectsWhenUsernameIsTaken() {
        when(userRepository.existsByUsername("reda")).thenReturn(true);
        RegisterRequest request = registerRequest("reda", "reda@test.com", PASSWORD, PASSWORD);

        assertThatThrownBy(() -> authService.register(request))
                .satisfies(error -> assertApiError(error, HttpStatus.CONFLICT, "Username is already taken"));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void register_rejectsWhenEmailIsTaken() {
        when(userRepository.existsByUsername("reda")).thenReturn(false);
        when(userRepository.existsByEmail("reda@test.com")).thenReturn(true);
        RegisterRequest request = registerRequest("reda", "reda@test.com", PASSWORD, PASSWORD);

        assertThatThrownBy(() -> authService.register(request))
                .satisfies(error -> assertApiError(error, HttpStatus.CONFLICT, "Email is already registered"));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void register_turnsConcurrentDuplicateIntoConflict() {
        when(userRepository.existsByUsername("reda")).thenReturn(false);
        when(userRepository.existsByEmail("reda@test.com")).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));
        RegisterRequest request = registerRequest("reda", "reda@test.com", PASSWORD, PASSWORD);

        assertThatThrownBy(() -> authService.register(request))
                .satisfies(error -> assertApiError(
                        error, HttpStatus.CONFLICT, "Username or email is already registered"));
    }

    // ---------- login ----------

    @Test
    void login_succeedsWithUsername() {
        User user = storedUser();
        when(userRepository.findByUsername("reda")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        LoginResponse response = authService.login(loginRequest("reda", PASSWORD));

        assertThat(response.token()).isEqualTo("jwt-token");
        verify(userRepository, never()).findByEmail(any(String.class));
    }

    @Test
    void login_fallsBackToEmailWhenUsernameIsUnknown() {
        User user = storedUser();
        when(userRepository.findByUsername("Reda@Test.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("reda@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        LoginResponse response = authService.login(loginRequest(" Reda@Test.com ", PASSWORD));

        assertThat(response.token()).isEqualTo("jwt-token");
    }

    @Test
    void login_rejectsUnknownUser() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("ghost")).thenReturn(Optional.empty());
        LoginRequest request = loginRequest("ghost", PASSWORD);

        assertThatThrownBy(() -> authService.login(request))
                .satisfies(error -> assertApiError(
                        error, HttpStatus.UNAUTHORIZED, "Invalid username or password"));

        verifyNoInteractions(jwtService);
    }

    @Test
    void login_rejectsWrongPassword() {
        when(userRepository.findByUsername("reda")).thenReturn(Optional.of(storedUser()));
        when(passwordEncoder.matches("wrong-password", "hashed")).thenReturn(false);
        LoginRequest request = loginRequest("reda", "wrong-password");

        assertThatThrownBy(() -> authService.login(request))
                .satisfies(error -> assertApiError(
                        error, HttpStatus.UNAUTHORIZED, "Invalid username or password"));

        verifyNoInteractions(jwtService);
    }
}