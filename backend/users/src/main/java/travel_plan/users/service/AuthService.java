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
    private static final Role DEFAULT_ROLE = Role.USER;
    private static final String INVALID_CREDENTIALS = "Invalid email or password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            PasswordEncoder passwordEncoder,
            UserRepository userRepository,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // public UserResponse register(RegisterRequest request) {
    //     String firstName = request.getUsername().trim();
    //     String email = normalizeEmail(request.getEmail());

    //     if (!request.getPassword().equals(request.getConfirmPassword())) {
    //         throw ApiException.badRequest("Passwords do not match");
    //     }
    //     if (userRepository.existsByEmail(email)) {
    //         throw ApiException.conflict("Email is already registered");
    //     }

    //     User user = new User();
    //     user.setFirstName(firstName);
    //     user.setLastName(request.getLastName().trim());
    //     user.setEmail(email);
    //     user.setPassword(passwordEncoder.encode(request.getPassword()));
    //     user.setPhone(request.getPhone().trim());
    //     user.setRole(DEFAULT_ROLE);
    //     user.setEnabled(true);

    //     try {
    //         user = userRepository.save(user);
    //     } catch (DataIntegrityViolationException e) {
    //         // Two requests registered the same email at the same time.
    //         throw ApiException.conflict("Email is already registered");
    //     }

    //     return UserResponse.from(user);
    // }

    public LoginResponse login(LoginRequest request) {
        String email = normalizeEmail(request.getUsername());

        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null
                || !passwordEncoder.matches(request.getPassword(), user.getPassword())
                || !user.isEnabled()) {
            throw ApiException.unauthorized(INVALID_CREDENTIALS);
        }

        return new LoginResponse(jwtService.generateToken(user));
    }

    public UserResponse getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        return UserResponse.from(user);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
