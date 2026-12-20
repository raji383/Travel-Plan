package travel_plan.users.dto.response;

import java.time.Instant;
import java.util.UUID;

import travel_plan.users.model.RoleChangeRequest;

public record RoleChangeRequestResponse(UUID id, UUID travelerId, String firstName, String lastName,
        String email, RoleChangeRequest.Status status, Instant createdAt, Instant reviewedAt) {
    public static RoleChangeRequestResponse from(RoleChangeRequest request, UserResponse user) {
        return new RoleChangeRequestResponse(request.getId(), request.getTravelerId(), user.username(),
                user.lastName(), user.email(), request.getStatus(), request.getCreatedAt(), request.getReviewedAt());
    }
}
