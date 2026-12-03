package travel_plan.travel.dto.response;

import java.util.UUID;

public record MediaResponse(
                UUID id,
                String url,
                String publicId) {
}
