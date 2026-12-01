package travel_plan.users.controller.auth;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import travel_plan.users.dto.request.LoginRequest;
import travel_plan.users.dto.request.RegisterRequest;
import travel_plan.users.dto.response.LoginResponse;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.service.AuthService;

import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // @PostMapping("/register")
    // @ResponseStatus(HttpStatus.CREATED)
    // public UserResponse register(
    //         @RequestBody @Valid RegisterRequest request) {

    //     return authService.register(request);
    // }

    @PostMapping("/login")
    public LoginResponse login(
            @RequestBody @Valid LoginRequest request) {

        return authService.login(request);
    }

    @GetMapping("/me")
    public UserResponse getMe(
            @RequestHeader("X-Authenticated-User-Id") UUID userId) {
        return authService.getCurrentUser(userId);
    }
}