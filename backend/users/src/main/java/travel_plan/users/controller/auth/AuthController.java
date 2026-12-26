package travel_plan.users.controller.auth;

import java.time.Duration;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import travel_plan.users.dto.request.LoginRequest;
import travel_plan.users.dto.request.RegisterRequest;
import travel_plan.users.dto.response.LoginResponse;
import travel_plan.users.dto.response.UserResponse;
import travel_plan.users.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final String cookieName;
    private final String cookiePath;
    private final boolean cookieSecure;
    private final String sameSite;
    private final Duration refreshTtl;

    public AuthController(AuthService authService) {
        this(authService, "refresh_token", "/api/auth", true, "Lax", Duration.ofDays(14));
    }

    @Autowired
    public AuthController(
            AuthService authService,
            @Value("${app.cookie.name:refresh_token}") String cookieName,
            @Value("${app.cookie.path:/api/auth}") String cookiePath,
            @Value("${app.cookie.secure:true}") boolean cookieSecure,
            @Value("${app.cookie.same-site:Lax}") String sameSite,
            @Value("${app.jwt.refresh-ttl:14d}") Duration refreshTtl) {
        this.authService = authService;
        this.cookieName = cookieName;
        this.cookiePath = cookiePath;
        this.cookieSecure = cookieSecure;
        this.sameSite = sameSite;
        this.refreshTtl = refreshTtl;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@RequestBody @Valid RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody @Valid LoginRequest request, HttpServletResponse response) {
        AuthService.AuthTokens tokens = authService.login(request);
        writeRefreshCookie(response, tokens.rawRefreshToken(), refreshTtl);
        return tokens.loginResponse();
    }

    @PostMapping("/refresh")
    public LoginResponse refresh(
            @CookieValue(name = "${app.cookie.name:refresh_token}", required = false) String refreshToken,
            HttpServletResponse response) {
        AuthService.AuthTokens tokens = authService.refresh(refreshToken);
        writeRefreshCookie(response, tokens.rawRefreshToken(), refreshTtl);
        return tokens.loginResponse();
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @CookieValue(name = "${app.cookie.name:refresh_token}", required = false) String refreshToken,
            HttpServletResponse response) {
        authService.logout(refreshToken);
        writeRefreshCookie(response, "", Duration.ZERO);
    }

    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll(
            @RequestHeader("X-Authenticated-User-Id") UUID userId,
            HttpServletResponse response) {
        authService.logoutAll(userId);
        writeRefreshCookie(response, "", Duration.ZERO);
    }

    @GetMapping("/me")
    public UserResponse getMe(@RequestHeader("X-Authenticated-User-Id") UUID userId) {
        return authService.getCurrentUser(userId);
    }

    private void writeRefreshCookie(HttpServletResponse response, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(cookieName, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(sameSite)
                .path(cookiePath)
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}