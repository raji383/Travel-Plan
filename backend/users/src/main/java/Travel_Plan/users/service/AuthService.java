package Travel_Plan.users.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import Travel_Plan.users.dto.request.LoginRequest;
import Travel_Plan.users.dto.request.RegisterRequest;
import Travel_Plan.users.dto.response.LoginResponse;
import Travel_Plan.users.dto.response.RegistrationResponse;
import Travel_Plan.users.exception.ApiException;
import Travel_Plan.users.model.User;
import Travel_Plan.users.repository.UserRepository;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(PasswordEncoder passwordEncoder, UserRepository userRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public RegistrationResponse register(RegisterRequest request) {
        // Implement registration logic here
        return new RegistrationResponse(request.getUsername(), request.getEmail());
    }

    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getUsername());
        if (user == null || !passwordEncoder.matches(
                request.getPassword(),
                user.getPassword())) {
            throw ApiException.unauthorized("Invalid username or password");
        }
        return new LoginResponse("dummy-token");
    }
}