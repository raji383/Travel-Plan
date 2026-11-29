package Travel_Plan.users.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import Travel_Plan.users.dto.request.LoginRequest;
import Travel_Plan.users.dto.request.RegisterRequest;
import Travel_Plan.users.dto.response.LoginResponse;
import Travel_Plan.users.dto.response.RegistrationResponse;
import Travel_Plan.users.exception.ApiException;
import Travel_Plan.users.model.User;
import Travel_Plan.users.repository.UserRepository;
import Travel_Plan.users.security.JwtService;

@Service
public class AuthService {
    private static final String DEFAULT_ROLE = "USER";
    private static final String INVALID_CREDENTIALS = "Invalid username or password";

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

    public RegistrationResponse register(RegisterRequest request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase();

        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw ApiException.badRequest("Passwords do not match");
        }
        if (userRepository.existsByUsername(username)) {
            throw ApiException.conflict("Username is already taken");
        }
        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("Email is already registered");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(DEFAULT_ROLE);

        try {
            userRepository.save(user);
        } catch (DataIntegrityViolationException e) {
            // Two requests registered the same username/email at the same time.
            throw ApiException.conflict("Username or email is already registered");
        }

        return new RegistrationResponse(user.getUsername(), user.getEmail(),user.getRole());
    }

    public LoginResponse login(LoginRequest request) {
        String identifier = request.getUsername().trim();

        // Accept either the username or the email in the "username" field.
        User user = userRepository.findByUsername(identifier)
                .or(() -> userRepository.findByEmail(identifier.toLowerCase()))
                .orElse(null);
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw ApiException.unauthorized(INVALID_CREDENTIALS);
        }

        return new LoginResponse(jwtService.generateToken(user));
    }
}