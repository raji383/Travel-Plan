package Travel_Plan.users.service;

import org.springframework.stereotype.Service;

import Travel_Plan.users.dto.request.LoginRequest;
import Travel_Plan.users.dto.request.RegisterRequest;
import Travel_Plan.users.dto.response.LoginResponse;
import Travel_Plan.users.dto.response.RegistrationResponse;

@Service
public class AuthService {

    public RegistrationResponse register(RegisterRequest request) {
        // Implement registration logic here
        return new RegistrationResponse(request.getUsername(), request.getEmail());
    }

    public LoginResponse login(LoginRequest request) {
        // Implement login logic here
        return new LoginResponse("dummy-token");
    }
}