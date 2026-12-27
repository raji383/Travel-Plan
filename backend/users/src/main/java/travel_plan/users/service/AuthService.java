package travel_plan.users.service;

import java.util.Locale;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import travel_plan.users.dto.request.LoginRequest;
import travel_plan.users.dto.request.RegisterRequest;
import travel_plan.users.dto.response.LoginResponse;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.exception.ApiException;
import travel_plan.users.model.Role;
import travel_plan.users.model.User;
import travel_plan.users.repository.UserRepository;
import travel_plan.users.security.JwtService;

@Service
public class AuthService {
    private static final String INVALID_CREDENTIALS = "Invalid email or password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthStateService authStateService;

    public AuthService(
            PasswordEncoder passwordEncoder,
            UserRepository userRepository,
            JwtService jwtService,
            AuthStateService authStateService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authStateService = authStateService;
    }

    public UserResponse register(RegisterRequest request) {
        String firstName = request.getUsername().trim();
        String email = normalizeEmail(request.getEmail());

        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw ApiException.badRequest("Passwords do not match");
        }
        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("Email is already registered");
        }

        User user = new User();
        user.setFirstName(firstName);
        user.setLastName(request.getLastName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone().trim());
        user.setRole(Role.TRAVELER);
        user.setEnabled(true);

        try {
            user = userRepository.save(user);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("Email is already registered");
        }

        return UserResponse.from(user);
    }

    public AuthTokens login(LoginRequest request) {
        String email = normalizeEmail(request.getUsername());

        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null
                || !passwordEncoder.matches(request.getPassword(), user.getPassword())
                || !user.isEnabled()) {
            throw ApiException.unauthorized(INVALID_CREDENTIALS);
        }

        String rawRefreshToken = authStateService.createSession(
                user.getId(), user.getRole().name(), user.getTokenVersion());
        return new AuthTokens(new LoginResponse(jwtService.generateToken(user)), rawRefreshToken);
    }

    public AuthTokens refresh(String rawToken) {
        AuthStateService.RotatedToken rotated = authStateService.rotate(rawToken);
        User user = userRepository.findById(rotated.userId())
                .orElseThrow(() -> {
                    authStateService.revokeAllSessions(rotated.userId());
                    return ApiException.unauthorized("User not found");
                });
        if (!user.isEnabled()) {
            authStateService.revokeAllSessions(user.getId());
            throw ApiException.unauthorized("Account is disabled");
        }

        authStateService.syncActiveUser(user.getId(), user.getRole().name(), user.getTokenVersion());
        return new AuthTokens(new LoginResponse(jwtService.generateToken(user)), rotated.rawRefreshToken());
    }

    public void logout(String rawToken) {
        authStateService.revokeByRawToken(rawToken);
    }

    public void logoutAll(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);

        UUID id = user.getId();
        String role = user.getRole().name();
        int version = user.getTokenVersion();
        authStateService.afterCommit(() -> {
            authStateService.revokeAllSessions(id);
            authStateService.syncActiveUser(id, role, version);
        });
    }

    public record AuthTokens(LoginResponse loginResponse, String rawRefreshToken) {}

    public UserResponse getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        return UserResponse.from(user);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
