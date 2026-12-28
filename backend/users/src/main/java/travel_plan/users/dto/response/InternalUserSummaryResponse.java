package travel_plan.users.dto.response;

import java.util.UUID;

public record InternalUserSummaryResponse(UUID userId, String username, String email, String lastName) {}
