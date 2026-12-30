package travel_plan.travel.service.client;

import java.util.UUID;

public record UserSummaryResponse(UUID userId, String username, String email, String lastName) {}
