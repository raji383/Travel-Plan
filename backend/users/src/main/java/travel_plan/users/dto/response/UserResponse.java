package travel_plan.users.dto.response;

/**
 * RegistrationResponse
 */
public record UserResponse(
    String username,
    String email,
    String role
) {
}