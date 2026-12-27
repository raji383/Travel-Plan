package travel_plan.users.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import travel_plan.users.dto.request.LoginRequest;
import travel_plan.users.dto.request.RegisterRequest;
import travel_plan.users.dto.response.LoginResponse;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.model.Role;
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

    @Mock
    private AuthStateService authStateService;

    @InjectMocks
    private AuthService authService;

    // ---------- helpers ----------

    private static RegisterRequest registerRequest(String username, String email, String password, String confirm) {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(username);
        request.setEmail(email);
        request.setPassword(password);
        request.setConfirmPassword(confirm);
        request.setLastName("User");
        request.setPhone("555-0100");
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
        user.setId(UUID.randomUUID());
        user.setFirstName("reda");
        user.setEmail("reda@test.com");
        user.setPassword("hashed");
        user.setRole(Role.TRAVELER);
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
    void register_savesNormalizedUserWithHashedPasswordAndTravelerRole() {
        when(userRepository.existsByEmail("reda@test.com")).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = authService.register(
                registerRequest("  reda ", "  Reda@Test.COM ", PASSWORD, PASSWORD));

        assertThat(response.username()).isEqualTo("reda");
        assertThat(response.email()).isEqualTo("reda@test.com");
        assertThat(response.role()).isEqualTo("TRAVELER");
        assertThat(response.enabled()).isTrue();
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPassword()).isEqualTo("hashed");
        assertThat(saved.getValue().getLastName()).isEqualTo("User");
        assertThat(saved.getValue().getPhone()).isEqualTo("555-0100");
    }

    @Test
    void register_rejectsWhenPasswordsDoNotMatch() {
        assertThatThrownBy(() -> authService.register(
                registerRequest("reda", "reda@test.com", PASSWORD, "Different1!")))
                .satisfies(error -> assertApiError(error, HttpStatus.BAD_REQUEST, "Passwords do not match"));
        verifyNoInteractions(userRepository);
    }

    @Test
    void register_rejectsWhenEmailIsTaken() {
        when(userRepository.existsByEmail("reda@test.com")).thenReturn(true);
        assertThatThrownBy(() -> authService.register(
                registerRequest("reda", "reda@test.com", PASSWORD, PASSWORD)))
                .satisfies(error -> assertApiError(error, HttpStatus.CONFLICT, "Email is already registered"));
        verify(userRepository, org.mockito.Mockito.never()).save(any(User.class));
    }

    @Test
    void register_mapsConcurrentDuplicateToConflict() {
        when(userRepository.existsByEmail("reda@test.com")).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));
        assertThatThrownBy(() -> authService.register(
                registerRequest("reda", "reda@test.com", PASSWORD, PASSWORD)))
                .satisfies(error -> assertApiError(error, HttpStatus.CONFLICT, "Email is already registered"));
    }

    @Test
    void register_createsTravelerAccountsByDefault() {
        when(userRepository.existsByEmail("reda@test.com")).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = authService.register(
                registerRequest("reda", "reda@test.com", PASSWORD, PASSWORD));

        assertThat(response.role()).isEqualTo("TRAVELER");
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(Role.TRAVELER);
    }

    // ---------- login ----------

    @Test
    void login_succeedsWithEmail() {
        User user = storedUser();
        assertThat(user.isEnabled()).isTrue();
        when(userRepository.findByEmail("reda@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        LoginResponse response = authService.login(loginRequest("reda@test.com", PASSWORD)).loginResponse();

        assertThat(response.token()).isEqualTo("jwt-token");
    }

    @Test
    void login_normalizesTheEmailBeforeLookingItUp() {
        User user = storedUser();
        when(userRepository.findByEmail("reda@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        LoginResponse response = authService.login(loginRequest(" Reda@Test.com ", PASSWORD)).loginResponse();

        assertThat(response.token()).isEqualTo("jwt-token");
    }

    @Test
    void login_rejectsUnknownUser() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());
        LoginRequest request = loginRequest("ghost@test.com", PASSWORD);

        assertThatThrownBy(() -> authService.login(request))
                .satisfies(error -> assertApiError(
                        error, HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        verifyNoInteractions(jwtService);
    }

    @Test
    void login_rejectsWrongPassword() {
        when(userRepository.findByEmail("reda@test.com")).thenReturn(Optional.of(storedUser()));
        when(passwordEncoder.matches("wrong-password", "hashed")).thenReturn(false);
        LoginRequest request = loginRequest("reda@test.com", "wrong-password");

        assertThatThrownBy(() -> authService.login(request))
                .satisfies(error -> assertApiError(
                        error, HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        verifyNoInteractions(jwtService);
    }

    @Test
    void login_rejectsDisabledUserWithoutIssuingAToken() {
        User user = storedUser();
        user.setEnabled(false);
        when(userRepository.findByEmail("reda@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(loginRequest("reda@test.com", PASSWORD)))
                .satisfies(error -> assertApiError(
                        error, HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        verifyNoInteractions(jwtService);
    }

    @Test
    void login_createsSessionBeforeReturningAccessToken() {
        User user = storedUser();
        user.setTokenVersion(0);
        when(userRepository.findByEmail("reda@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "hashed")).thenReturn(true);
        when(authStateService.createSession(user.getId(), "TRAVELER", 0)).thenReturn("refresh-token");
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        AuthService.AuthTokens tokens = authService.login(loginRequest("reda@test.com", PASSWORD));

        assertThat(tokens.loginResponse().token()).isEqualTo("jwt-token");
        assertThat(tokens.rawRefreshToken()).isEqualTo("refresh-token");
        verify(authStateService).createSession(user.getId(), "TRAVELER", 0);
    }

    @Test
    void refresh_returnsRotatedTokensAndSyncsTheUserState() {
        UUID id = UUID.randomUUID();
        User user = storedUser();
        user.setId(id);
        user.setTokenVersion(0);
        when(authStateService.rotate("old-token"))
                .thenReturn(new AuthStateService.RotatedToken(id, "family", "new-token"));
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("new-jwt");

        AuthService.AuthTokens result = authService.refresh("old-token");

        assertThat(result.loginResponse().token()).isEqualTo("new-jwt");
        assertThat(result.rawRefreshToken()).isEqualTo("new-token");
        verify(authStateService).syncActiveUser(id, "TRAVELER", 0);
    }

    @Test
    void refresh_revokesSessionsWhenUserWasDeletedOrDisabled() {
        UUID id = UUID.randomUUID();
        when(authStateService.rotate("token"))
                .thenReturn(new AuthStateService.RotatedToken(id, "family", "next"));
        when(userRepository.findById(id)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> authService.refresh("token"))
                .satisfies(error -> assertApiError(error, HttpStatus.UNAUTHORIZED, "User not found"));
        verify(authStateService).revokeAllSessions(id);

        User disabled = storedUser();
        disabled.setId(id);
        disabled.setEnabled(false);
        when(userRepository.findById(id)).thenReturn(Optional.of(disabled));
        assertThatThrownBy(() -> authService.refresh("token"))
                .satisfies(error -> assertApiError(error, HttpStatus.UNAUTHORIZED, "Account is disabled"));
        verify(authStateService, org.mockito.Mockito.times(2)).revokeAllSessions(id);
        verifyNoInteractions(jwtService);
    }

    @Test
    void logoutDelegatesTokenRevocation() {
        authService.logout("refresh-token");
        verify(authStateService).revokeByRawToken("refresh-token");
    }

    @Test
    void logoutAllIncrementsTokenVersionAndRevokesAfterCommit() {
        UUID id = UUID.randomUUID();
        User user = storedUser();
        user.setId(id);
        user.setTokenVersion(4);
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        org.mockito.Mockito.doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(authStateService).afterCommit(any(Runnable.class));

        authService.logoutAll(id);

        assertThat(user.getTokenVersion()).isEqualTo(5);
        verify(authStateService).revokeAllSessions(id);
        verify(authStateService).syncActiveUser(id, "TRAVELER", 5);
    }

    @Test
    void getCurrentUser_returnsTheMatchingSafeResponse() {
        UUID id = UUID.randomUUID();
        User user = storedUser();
        user.setId(id);
        user.setLastName("User");
        user.setPhone("555-0100");
        when(userRepository.findById(id)).thenReturn(Optional.of(user));

        UserResponse response = authService.getCurrentUser(id);

        assertThat(response.id()).isEqualTo(id);
        assertThat(response.username()).isEqualTo("reda");
        assertThat(response.email()).isEqualTo("reda@test.com");
        assertThat(response.lastName()).isEqualTo("User");
        assertThat(response.phone()).isEqualTo("555-0100");
        assertThat(response.enabled()).isTrue();
    }

    @Test
    void getCurrentUser_returnsNotFoundForAnUnknownId() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.getCurrentUser(id))
                .satisfies(error -> assertApiError(error, HttpStatus.NOT_FOUND, "User not found"));
    }
}
