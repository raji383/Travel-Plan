package travel_plan.travel.service.client;

import java.util.UUID;

public record UserPaypalEmailResponse(UUID userId, String paypalEmail) {}