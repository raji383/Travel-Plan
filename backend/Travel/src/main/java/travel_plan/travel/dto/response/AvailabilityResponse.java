package travel_plan.travel.dto.response;

import java.util.UUID;

public record AvailabilityResponse(UUID travelId, int capacity, long taken, long available) {}