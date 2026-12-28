package travel_plan.users.dto.response;

import java.util.UUID;

import travel_plan.users.model.User;

public record PublicManagerProfileResponse(UUID id, String firstName, String lastName) {
    public static PublicManagerProfileResponse from(User user) {
        return new PublicManagerProfileResponse(user.getId(), user.getFirstName(), user.getLastName());
    }
}
