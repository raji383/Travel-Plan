package travel_plan.users.dto.response;

import java.util.UUID;

public record PaypalEmailResponse(UUID userId, String paypalEmail) {}