package travel_plan.users.dto.response;

import java.time.Instant;
import java.util.UUID;

import travel_plan.users.model.RoleChangeRequest;

public record RoleChangeRequestResponse(UUID id, UUID travelerId, String firstName, String lastName,
        String email, RoleChangeRequest.Status status, Instant createdAt, Instant reviewedAt,
        boolean travelerExists) {

    public RoleChangeRequestResponse(UUID id, UUID travelerId, String firstName, String lastName,
            String email, RoleChangeRequest.Status status, Instant createdAt, Instant reviewedAt) {
        this(id, travelerId, firstName, lastName, email, status, createdAt, reviewedAt, true);
    }

    public static RoleChangeRequestResponse from(RoleChangeRequest request, UserResponse user) {
        return new RoleChangeRequestResponse(request.getId(), request.getTravelerId(),
                user == null ? null : user.username(), user == null ? null : user.lastName(),
                user == null ? null : user.email(), request.getStatus(), request.getCreatedAt(),
                request.getReviewedAt(), user != null);
    }
}
