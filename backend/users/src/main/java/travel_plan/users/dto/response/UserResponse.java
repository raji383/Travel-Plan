package travel_plan.users.dto.response;

import java.util.UUID;

import travel_plan.users.model.User;

public record UserResponse(
    UUID id,
    String username,
    String email,
    String role,
    String lastName,
    String phone,
    boolean enabled
) {
    public UserResponse(String username, String email, String role) {
        this(null, username, email, role, null, null, true);
    }

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFirstName(),
                user.getEmail(),
                user.getRole().name(),
                user.getLastName(),
                user.getPhone(),
                user.isEnabled());
    }
}