package travel_plan.users.controller.internal;

import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import travel_plan.users.repository.UserRepository;

@RestController
@RequestMapping("/internal/auth")
public class InternalAuthStateController {
    private final UserRepository userRepository;
    private final String internalToken;

    public InternalAuthStateController(
            UserRepository userRepository,
            @Value("${app.internal-token}") String internalToken) {
        this.userRepository = userRepository;
        this.internalToken = internalToken;
    }

    @GetMapping("/users/{id}/state")
    public ResponseEntity<AuthUserState> getUserState(
            @PathVariable UUID id,
            @RequestHeader(value = "X-Internal-Token", required = false) String token) {
        if (!Objects.equals(internalToken, token)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        return userRepository.findById(id)
                .map(user -> ResponseEntity.ok(new AuthUserState(
                        user.getId(), user.getRole().name(), user.getTokenVersion(), "ACTIVE")))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    public record AuthUserState(UUID userId, String role, int tokenVersion, String status) {}
}
