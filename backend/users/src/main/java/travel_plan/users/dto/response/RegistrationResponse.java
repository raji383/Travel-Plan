package travel_plan.users.dto.response;

/**
 * RegistrationResponse
 */
public record RegistrationResponse(
    String username,
    String email,
    String role
) {
}